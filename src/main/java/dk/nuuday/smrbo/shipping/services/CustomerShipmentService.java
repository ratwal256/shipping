package dk.nuuday.smrbo.shipping.services;

import dk.nuuday.smrbo.events.OrderCancelledEvent;
import dk.nuuday.smrbo.events.accounting.AbstractAccountingEvent;
import dk.nuuday.smrbo.events.accounting.CustomerOrderReportingEvent;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.model.stock.ItemDetails;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.entities.CustomerDeliveryAddress;
import dk.nuuday.smrbo.shipping.entities.CustomerShipment;
import dk.nuuday.smrbo.shipping.entities.CustomerShipmentItem;
import dk.nuuday.smrbo.shipping.mappers.CustomerShipmentRequestMapper;
import dk.nuuday.smrbo.shipping.mappers.CustomerShipmentsResponseMapper;
import dk.nuuday.smrbo.shipping.mappers.ShipmentResponseMapper;
import dk.nuuday.smrbo.shipping.model.frontend.FrontendNotification;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetailsType;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerDetails;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentItemUpdate;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentRequest;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentUpdate;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentsResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryAddress;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryDetails;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryMethod;
import dk.nuuday.smrbo.shipping.model.shipment.customer.RetryCustomerOrderRequest;
import dk.nuuday.smrbo.shipping.repositories.CustomerDeliveryAddressRepository;
import dk.nuuday.smrbo.shipping.repositories.CustomerShipmentItemRepository;
import dk.nuuday.smrbo.shipping.repositories.CustomerShipmentRepository;
import dk.nuuday.smrbo.shipping.services.events.CustomerShipmentEventReceiverService;
import dk.nuuday.smrbo.shipping.services.facade.IrisServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static dk.nuuday.smrbo.shipping.utils.SerialDetailUtils.getSerialType;

@Service
@Slf4j
@RequiredArgsConstructor
public class CustomerShipmentService {
    private final IrisServiceFacade irisServiceFacade;
    private final CustomerShipmentRepository customerShipmentRepository;
    private final CustomerShipmentItemRepository customerShipmentItemRepository;
    private final CustomerDeliveryAddressRepository customerDeliveryAddressRepository;
    private final CustomerShipmentRequestMapper mapper;
    private final StockServiceFacade stockServiceFacade;
    private final ShipmentResponseMapper responseMapper;
    private final CustomerShipmentEventReceiverService customerShipmentEventReceiverService;
    private final FrontendNotifierService frontendNotifierService;
    private final CustomerShipmentsResponseMapper customerShipmentsResponseMapper;
    private final ShipmentCallbackService shipmentCallbackService;
    private final Tracer tracer;
    private final KafkaTemplate<String, AbstractAccountingEvent> kafkaTemplate;
    public static final String ACCOUNTING_KAFKA_TOPIC = "accounting";
    public CustomerShipmentResponse createCustomerShipment(final CustomerShipmentRequest request) throws InputErrorException {

        validateReservation(request);
        var currentShipment = customerShipmentRepository.findCustomerShipmentByShipmentReference(request.getShipmentTrackingId());

        if (currentShipment != null) {
            throw new InputErrorException("shipmentTrackingId: A shipment already exists with tracking id " + request.getShipmentTrackingId());
        }

        var response = new CustomerShipmentResponse();
        if (request.getDeliveryMethod() != DeliveryMethod.STORE_PICKUP) {
            response = irisServiceFacade.createCustomerShipment(request);
            if (response.getResult() != Result.SUCCESS) {
                log.error("Failed to create request in IRIS: {}", response);
                return CustomerShipmentResponse.builder()
                    .message(response.getMessage())
                    .trackingId(response.getTrackingId())
                    .result(Result.valueOf(response.getResult().toString()))
                    .build();
            }
            log.info("iris response {}", response);
        } else {
            response.setResult(Result.SUCCESS);
        }


        final var shipment = mapper.requestToCustomerShipment(request);
        final var deliveryAddress = mapper.requestToCustomerDeliveryAddress(request);
        final var items = mapper.deliveryItemsToCustomerShipmentItems(request.getDeliveryItems());
        customerShipmentRepository.save(shipment);

        customerDeliveryAddressRepository.save(deliveryAddress);
        items.forEach(item -> {
            item.setCustomerShipment(shipment);
            customerShipmentItemRepository.save(item);

            if (request.getDeliveryMethod() == DeliveryMethod.HOME_DELIVERY) {
                CustomerOrderReportingEvent event = CustomerOrderReportingEvent.builder()
                    .shipmentReference(request.getShipmentTrackingId())
                    .createdAt(LocalDateTime.now().withNano(0))
                    .deliveryMethod(request.getDeliveryMethod().name())
                    .quoteNumber(request.getQuoteNumber())
                    .itemReference(item.getReference())
                    .itemNumber(item.getItemNumber())
                    .deliveryDate(
                        request.getDeliveryDetails().getRequestedDeliveryDate() != null
                            ? request.getDeliveryDetails().getRequestedDeliveryDate().atStartOfDay()
                            : null
                    )
                    .status("CREATED")
                    .error(null)
                    .build();

                log.info("Publishing CustomerOrderReportingEvent to AccountingService event {}", event);

                kafkaTemplate.send(ACCOUNTING_KAFKA_TOPIC, event);

                log.info("Successfully published CustomerOrderReportingEvent event {}", event);

            }
        });

        response.setShipmentTrackingId(request.getShipmentTrackingId());
        response.setRootReference(request.getRootReference());
        response.setTrackingId(getTrackingId());
        response.setQuoteNumber(request.getQuoteNumber());
        response.setDeliveryItems(responseMapper.deliveryItemsToRespose(request.getDeliveryItems()));
        response.setMessage("Shipment Created");

        if (request.getDeliveryMethod() == DeliveryMethod.STORE_PICKUP) {
            frontendNotifierService.sendNotificationToFrontend(FrontendNotification.builder()
                .type("storePickup")
                .storeId(request.getStoreId())
                .payload("update")
                .build());
        }

        return response;
    }

    private void validateReservation(CustomerShipmentRequest request) throws InputErrorException {
        log.info("Validating reservation for rootReference {}", request.getRootReference());
        var reservationStatusOptional = stockServiceFacade.getReservationStatus(request.getRootReference());

        if (reservationStatusOptional.isEmpty()) {
            throw new InputErrorException("Found no reservation with rootReference " + request.getRootReference());
        } else {
            var reservationStatus = reservationStatusOptional.get();
            if (request.getStoreId() != null && reservationStatus.getItems().stream().noneMatch(reservation -> request.getStoreId().equals(reservation.getStoreId()))) {
                throw new InputErrorException("Reservation store ID does not match requested store ID");
            }
            for (var item : request.getDeliveryItems()) {
                if (reservationStatus.getItems().stream().noneMatch(reservation ->
                    reservation.getItemNumber().equals(item.getItemNumber()) &&
                        reservation.getReference().equals(item.getReference()))) {

                    throw new InputErrorException("Reservation did not contain reference " + item.getReference() + " with itemNumber " + item.getItemNumber());
                }
            }
        }
    }

    public CustomerShipmentResponse cancelCustomerShipment(final String shipmentTrackingId) throws InputErrorException {
        final var customerShipment = customerShipmentRepository.findCustomerShipmentByShipmentReference(shipmentTrackingId);

        if (customerShipment != null) {

            final var allowsCancelStatuses = List.of(ShipmentItemStatus.CREATED, ShipmentItemStatus.ACCEPTED, ShipmentItemStatus.DELAYED, ShipmentItemStatus.RESERVED);
            for (var item : customerShipment.getItems()) {
                if (!allowsCancelStatuses.contains(item.getStatus())) {
                    throw new InputErrorException("Shipment has reference " + item.getReference() + " in status " + item.getStatus() + " that cannot be cancelled");
                }
            }

            customerShipment.setCancelledAt(LocalDateTime.now());
            customerShipmentRepository.save(customerShipment);

            // special case for canceling click and collect.
            // As we don't have a shipment in iris, we need to send an event to the receiver service from here.
            if (customerShipment.getDeliveryMethod() == DeliveryMethod.STORE_PICKUP) {

                if (customerShipment.getItems().stream().anyMatch(item -> item.getStatus() == ShipmentItemStatus.RESERVED)) {
                    for (var item : customerShipment.getItems()) {
                        if (item.getStatus() == ShipmentItemStatus.RESERVED) {
                            item.setStatus(ShipmentItemStatus.CANCEL_CREATED);
                        } else {
                            item.setStatus(ShipmentItemStatus.CANCELLED);
                        }
                    }
                    customerShipmentRepository.save(customerShipment);
                } else {
                    final var orderCancelledEvent = new OrderCancelledEvent();
                    orderCancelledEvent.setShipmentTrackingId(customerShipment.getShipmentReference());
                    orderCancelledEvent.setOrderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name());
                    orderCancelledEvent.setOrderLines(mapper.deliveryItemsToOrderLines(customerShipment.getItems()));

                    try {
                        customerShipmentEventReceiverService.receiveEvents(orderCancelledEvent);
                        for (var item : customerShipment.getItems()) {
                            stockServiceFacade.cancelReservation(item.getReference());
                            log.info("Cancelled reservation for item reference {}", item.getReference());
                        }
                    } catch (Exception e) {
                        log.error("Failed to send OrderCancelledEvent to event receiver service {}", e.getMessage());
                    }
                }

                frontendNotifierService.sendNotificationToFrontend(FrontendNotification.builder()
                    .type("storePickup")
                    .storeId(customerShipment.getStoreId())
                    .payload("update")
                    .build());

                return CustomerShipmentResponse.builder()
                    .trackingId(getTrackingId())
                    .message("Shipment with shipmentTrackingId " + shipmentTrackingId + " is a store pickup and cancelled")
                    .result(Result.SUCCESS)
                    .rootReference(customerShipment.getReference())
                    .shipmentTrackingId(customerShipment.getShipmentReference())
                    .deliveryItems(mapper.deliveryItemsFromCustomerShipmentItems(customerShipment.getItems()))
                    .build();
            }

            CustomerShipmentResponse cancelResponse = irisServiceFacade.cancelCustomerShipment(customerShipment.getShipmentReference());
            if (cancelResponse.getResult() == Result.SUCCESS) {
                cancelResponse.setMessage("Shipment cancelled");
            }
            cancelResponse.setShipmentTrackingId(customerShipment.getShipmentReference());
            cancelResponse.setRootReference(customerShipment.getReference());
            cancelResponse.setDeliveryItems(mapper.deliveryItemsFromCustomerShipmentItems(customerShipment.getItems()));
            return cancelResponse;
        }

        throw new InputErrorException("Shipment with shipmentTrackingId " + shipmentTrackingId + " not found");
    }

    public CustomerShipmentsResponse listStorePickupShipments(final Integer storeId,
                                                              final ShipmentItemStatus status,
                                                              final String searchInput,
                                                              final LocalDate fromDate,
                                                              final LocalDate toDate,
                                                              final @NotNull Integer pageNumber,
                                                              final @Min(1) @Max(100) Integer pageSize,
                                                              final Sort.Direction sortDirection) {

        final var page =
            PageRequest.of(pageNumber, pageSize, Sort.by(new Sort.Order(sortDirection, "createdAt")));

        var result = customerShipmentRepository.findItems(storeId, status, convertSearchTerm(searchInput), fromDate, toDate, page);
        var storePickupShipments = customerShipmentsResponseMapper.toStorePickupShipments(result.toList());

        return CustomerShipmentsResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Success")
            .storePickupShipments(storePickupShipments)
            .pageNumber(result.getNumber())
            .pageSize(result.getSize())
            .totalNumberOfItems(result.getTotalElements())
            .totalNumberOfPages(result.getTotalPages())
            .build();
    }

    public CustomerShipmentsResponse getStorePickupShipment(final String shipmentTrackingId) throws InputErrorException {
        var shipment = customerShipmentRepository.findCustomerShipmentByShipmentReference(shipmentTrackingId);

        if (shipment == null) {
            throw new InputErrorException("Shipment with shipmentTrackingId " + shipmentTrackingId + " not found");
        }

        return CustomerShipmentsResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Success")
            .storePickupShipments(customerShipmentsResponseMapper.toStorePickupShipments(List.of(shipment)))
            .pageNumber(0)
            .pageSize(1)
            .totalNumberOfItems(1)
            .totalNumberOfPages(1)
            .build();
    }

    @Nullable
    private static String convertSearchTerm(String input) {
        if (input != null) {
            return "%" + input + "%";
        }
        return null;
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }

    public CustomerShipmentResponse retryCustomerShipments(@Valid RetryCustomerOrderRequest request) throws InputErrorException {

        for (var shipmentReference : request.getShipmentReferences()) {

            CustomerShipment customerShipment = customerShipmentRepository.findCustomerShipmentByShipmentReference(shipmentReference);

            List<CustomerShipmentItem> customerShipmentItemList = customerShipment.getItems().stream().filter(i -> ShipmentItemStatus.REJECTED.equals(i.getStatus())).toList();

//            CustomerShipmentItem customerShipmentItem = customerShipmentItemRepository.getReferenceById(itemReference); //findById(ref);// findById(itemReference);
            log.info("checking CustomerShipmentItem {}", customerShipmentItemList);

            if(!customerShipmentItemList.isEmpty()) {
                CustomerDeliveryAddress customerDeliveryAddress = customerDeliveryAddressRepository.getReferenceById(shipmentReference);

                var retryCustomerShipment = buildShipmentRequest(customerShipmentItemList, customerDeliveryAddress);

                log.info("checking buildShipmentRequest{}", retryCustomerShipment);

                var response = new CustomerShipmentResponse();

                response = irisServiceFacade.createCustomerShipment(retryCustomerShipment);
                if (response.getResult() != Result.SUCCESS) {
                    log.error("Failed to create request retryRequest in IRIS: {}", response);
                    return CustomerShipmentResponse.builder()
                        .message(response.getMessage())
                        .trackingId(response.getTrackingId())
                        .result(Result.valueOf(response.getResult().toString()))
                        .build();
                }
                customerShipmentItemList.forEach(item -> {
                    item.setStatus(ShipmentItemStatus.CREATED);
                    item.setError(null);
                });

                customerShipmentItemRepository.saveAll(customerShipmentItemList);

                log.info("retry iris response {}", response);

            }
        }

        return null;
    }

    public static CustomerShipmentRequest buildShipmentRequest(List<CustomerShipmentItem> customerShipmentItemList, CustomerDeliveryAddress customerDeliveryAddress) {

        CustomerShipment customerShipment = customerShipmentItemList.getFirst().getCustomerShipment();

        final var customerDetails = CustomerDetails.builder()
            .email(customerShipment.getCustomerEmail())
            .mobileNumber(customerShipment.getCustomerMobileNumber())
            .name(customerShipment.getCustomerName())
            .build();

        final var deliveryAddress = DeliveryAddress.builder()
            .addressLine1(customerDeliveryAddress.getAddressLine1())
            .addressLine2(customerDeliveryAddress.getAddressLine2())
            .addressLine3(customerDeliveryAddress.getAddressLine3())
            .addressLine4(customerDeliveryAddress.getAddressLine4())
            .addressLine5(customerDeliveryAddress.getAddressLine5())
            .build();

        final var deliveryDetails = DeliveryDetails.builder()
            .partialDeliveryAllowed(customerShipment.isPartialDeliveryAllowed())
            .deliveryAddress(deliveryAddress)
            .courier(dk.nuuday.smrbo.model.iris.DeliveryDetails.CourierEnum.POSTNORD)
            .build();

        final var items = customerShipmentItemList.stream()
            .map(customerShipmentItem -> DeliveryItem.builder()
                .reference(customerShipmentItem.getReference())
                .itemNumber(customerShipmentItem.getItemNumber())
                .build()
            )
            .toList();

        return CustomerShipmentRequest.builder()
            .shipmentTrackingId(customerShipment.getShipmentReference())
            .rootReference(customerShipment.getReference())
            .callbackURL(customerShipment.getCallbackUrl())
            .warehouseId(1)
            .deliveryMethod(DeliveryMethod.HOME_DELIVERY)
            .customerDetails(customerDetails)
            .deliveryDetails(deliveryDetails)
            .deliveryItems(items)
            .quoteNumber(customerShipment.getQuoteNumber())
            .retryFlag(true)
            .build();
    }

    public void retryShipmentCallback(@Valid List<String> shipmentRefrencesList) throws InputErrorException {

        // find all customerShipments
        var customerShipments = customerShipmentRepository.findByShipmentReferenceIn(shipmentRefrencesList);

        for (var shipment : customerShipments) {

            if (StringUtils.isNotEmpty(shipment.getCallbackUrl())) {

                final List<CustomerShipmentItemUpdate> itemUpdates = new ArrayList<>();

                for (CustomerShipmentItem item : shipment.getItems()) {

                    final var irisItem = stockServiceFacade.getItemDetailsByItemNumber(item.getItemNumber());
                    final var description = irisItem.map(ItemDetails::getDescription).orElse(null);

                    final var update = CustomerShipmentItemUpdate.builder()
                        .reference(item.getReference())
                        .itemNumber(item.getItemNumber())
                        .description(description)
                        .expectedDeliveryDate(item.getDeliveryDate())
                        .errorMessage(item.getError())
                        .shipmentStatus(item.getStatus())
                        .orderedQuantity(item.getQuantity())
                        .shippedQuantity(item.getShippedQuantity())
                        .trackingNumber(item.getTrackAndTrace())
                        .build();

                    if (item.getSerialNumber() != null) {

                        final var irisSerialType = irisItem.map(ItemDetails::getItemSerialType).orElse(null);
                        var serialType = irisSerialType != null ? SerialDetailsType.valueOf(irisSerialType.name()) : getSerialType(item.getSerialNumber());

                        if (serialType == SerialDetailsType.NONE) {
                            serialType = irisServiceFacade.getIrisItemByItemNumber(item.getItemNumber())
                                .map(catalogResponse -> {
                                    if ("mac12".equalsIgnoreCase(catalogResponse.getSerialNumberCatagory())) {
                                        return SerialDetailsType.MAC_ADDRESS;
                                    }
                                    return SerialDetailsType.NONE;
                                })
                                .orElse(serialType);
                        }

                        update.setSerialDetail(List.of(SerialDetails.builder()
                            .type(serialType)
                            .value(item.getSerialNumber())
                            .build()));
                    }

                    itemUpdates.add(update);
                }

                final var shipmentUpdate = CustomerShipmentUpdate.builder()
                    .shipmentTrackingId(shipment.getShipmentReference())
                    .rootReference(shipment.getReference())
                    .items(itemUpdates)
                    .build();

                if (shipment.getStoreId() != null) {
                    shipmentUpdate.setStoreId(shipment.getStoreId());
                } else {
                    shipmentUpdate.setWarehouseId(1);
                }

                shipmentCallbackService.sendShipmentCallback(shipmentUpdate, shipment.getCallbackUrl());


            }

        }
    }
}
