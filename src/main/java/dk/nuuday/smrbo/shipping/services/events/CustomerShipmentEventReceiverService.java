package dk.nuuday.smrbo.shipping.services.events;

import dk.nuuday.smrbo.events.AbstractShipmentEvent;
import dk.nuuday.smrbo.events.OrderAcceptedEvent;
import dk.nuuday.smrbo.events.OrderCancelledEvent;
import dk.nuuday.smrbo.events.OrderLineDelayedEvent;
import dk.nuuday.smrbo.events.OrderLineSerialInfoEvent;
import dk.nuuday.smrbo.events.OrderLineTrackAndTraceEvent;
import dk.nuuday.smrbo.events.OrderPickReleaseEvent;
import dk.nuuday.smrbo.events.OrderRejectedEvent;
import dk.nuuday.smrbo.events.OrderShippedEvent;
import dk.nuuday.smrbo.events.accounting.AbstractAccountingEvent;
import dk.nuuday.smrbo.events.accounting.CustomerOrderReportingEvent;
import dk.nuuday.smrbo.events.stock.AbstractStockEvent;
import dk.nuuday.smrbo.events.stock.ItemMoveEvent;
import dk.nuuday.smrbo.events.stock.ItemRemoveEvent;
import dk.nuuday.smrbo.events.stock.SerialDetail;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.model.stock.ItemDetails;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.shipping.entities.CustomerShipmentItem;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetailsType;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentItemUpdate;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentUpdate;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryMethod;
import dk.nuuday.smrbo.shipping.repositories.CustomerShipmentItemRepository;
import dk.nuuday.smrbo.shipping.repositories.CustomerShipmentRepository;
import dk.nuuday.smrbo.shipping.services.ShipmentCallbackService;
import dk.nuuday.smrbo.shipping.services.facade.IrisServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.util.*;

import static dk.nuuday.smrbo.shipping.utils.SerialDetailUtils.getSerialType;

@Service
@Slf4j
@RequiredArgsConstructor
public class CustomerShipmentEventReceiverService {
    private final CustomerShipmentItemRepository shipmentItemRepository;
    private final CustomerShipmentRepository shipmentRepository;
    private final StockServiceFacade stockServiceFacade;
    private final ShipmentCallbackService shipmentCallbackService;
    private final IrisServiceFacade irisServiceFacade;
    private final KafkaTemplate<String, AbstractAccountingEvent> kafkaTemplate;
    public static final String ACCOUNTING_KAFKA_TOPIC = "accounting";

    public void receiveEvents(AbstractShipmentEvent event) throws InputErrorException {
        if (CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name().equals(event.getOrderType())) {

            List<CustomerShipmentItem> updatedItems = Collections.emptyList();

            if (event instanceof OrderAcceptedEvent orderAcceptedEvent) {
                updatedItems = handleOrderAcceptedEvent(orderAcceptedEvent);
            } else if (event instanceof OrderRejectedEvent orderFailedEvent) {
                updatedItems = handleOrderFailedEvent(orderFailedEvent);
            } else if (event instanceof OrderPickReleaseEvent orderPickReleaseEvent) {
                updatedItems = handleOrderPickReleaseEvent(orderPickReleaseEvent);
            } else if (event instanceof OrderShippedEvent orderShippedEvent) {
                updatedItems = handleOrderShippedEvent(orderShippedEvent);
            } else if (event instanceof OrderLineSerialInfoEvent serialInfoEvent) {
                updatedItems = handleSerialInfoEvent(serialInfoEvent);
            } else if (event instanceof OrderLineTrackAndTraceEvent trackAndTraceEvent) {
                updatedItems = handleTrackAndTraceEvent(trackAndTraceEvent);
            } else if (event instanceof OrderLineDelayedEvent orderLineDelayedEvent) {
                updatedItems = handleDelayedEvent(orderLineDelayedEvent);
            } else if (event instanceof OrderCancelledEvent orderCancelledEvent) {
                updatedItems = handleOrderCancelledEvent(orderCancelledEvent);
            }

            if (!updatedItems.isEmpty()) {
                publishUpdatedShipment(updatedItems);
            }
        }
    }

    public void receiveEvents(AbstractStockEvent event) throws InputErrorException {
        if (event instanceof ItemRemoveEvent itemRemoveEvent) {
            handleItemRemovedEvent(itemRemoveEvent);
        } else if (event instanceof ItemMoveEvent itemMoveEvent) {
            handleItemMoveEvent(itemMoveEvent);
        }
    }

    private void handleItemMoveEvent(final ItemMoveEvent itemMoveEvent) throws InputErrorException {
        if (itemMoveEvent.getRootReference() != null) {
            log.info("Item move event for rootReference {}", itemMoveEvent.getRootReference());
            var shipmentItemOptional = getShipmentItem(itemMoveEvent.getReference());
            if (shipmentItemOptional.isPresent()) {
                var shipmentItem = shipmentItemOptional.get();
                log.info("Updating shipment item status to reserved");
                shipmentItem.setStatus(ShipmentItemStatus.RESERVED);
                if (itemHasSerialInformation(shipmentItem.getItemNumber()) && itemMoveEvent.getSerialDetails() != null) {
                    shipmentItem.setSerialNumber(itemMoveEvent.getSerialDetails().stream().map(SerialDetail::getValue).findFirst().orElse(null));
                }
                shipmentItemRepository.save(shipmentItem);

                var shipment = shipmentRepository.findCustomerShipmentByShipmentReference(itemMoveEvent.getShipmentTrackingId());
                boolean isReadyForPickUp = shipment.getItems().stream().filter(customerShipmentItem -> customerShipmentItem.getStatus() != ShipmentItemStatus.RESERVED).findAny().isEmpty();

                if (isReadyForPickUp) {
                    publishUpdatedShipment(shipment.getItems());
                }
            }
        }
    }

    private List<CustomerShipmentItem> handleOrderCancelledEvent(final OrderCancelledEvent orderCancelledEvent) {
        final var updatedItems = new ArrayList<CustomerShipmentItem>();
        if (orderCancelledEvent.getShipmentTrackingId() != null) {
            log.info("Order cancelled event for shipmentTrackingId {}", orderCancelledEvent.getShipmentTrackingId());

            var shipment = shipmentRepository.findCustomerShipmentByShipmentReference(orderCancelledEvent.getShipmentTrackingId());
            if (shipment != null) {
                for (CustomerShipmentItem shipmentItem : shipment.getItems()) {
                    log.info("Changing status to CANCELLED");
                    shipmentItem.setStatus(ShipmentItemStatus.CANCELLED);
                    shipmentItemRepository.save(shipmentItem);
                    updatedItems.add(shipmentItem);

                    if(DeliveryMethod.HOME_DELIVERY.equals(shipment.getDeliveryMethod())) {
                        sendCustomerOrderReportingEvent(shipmentItem);
                    }

                }
            }
        }
        return updatedItems;
    }

    private List<CustomerShipmentItem> handleDelayedEvent(final OrderLineDelayedEvent orderLineDelayedEvent) {
        final var updatedItems = new ArrayList<CustomerShipmentItem>();
        if (orderLineDelayedEvent.getShipmentTrackingId() != null) {
            log.info("Shipment delayed event for shipmentTrackingId {}", orderLineDelayedEvent.getShipmentTrackingId());

            final var reference = orderLineDelayedEvent.getReference();
            final Optional<CustomerShipmentItem> itemOptional = getShipmentItem(reference);
            if (itemOptional.isPresent()) {
                final var shipmentItem = itemOptional.get();
                shipmentItem.setDeliveryDate(orderLineDelayedEvent.getNewDeliveryDate());
                shipmentItem.setStatus(ShipmentItemStatus.DELAYED);
                shipmentItemRepository.save(shipmentItem);

                updatedItems.add(shipmentItem);

                sendCustomerOrderReportingEvent(shipmentItem);

            }
        }
        return updatedItems;
    }

    private List<CustomerShipmentItem> handleOrderPickReleaseEvent(final OrderPickReleaseEvent orderPickReleaseEvent) {
        final var updatedItems = new ArrayList<CustomerShipmentItem>();
        if (orderPickReleaseEvent.getShipmentTrackingId() != null) {
            log.info("Order pick release event for shipmentTrackingId {}", orderPickReleaseEvent.getShipmentTrackingId());
            for (OrderPickReleaseEvent.PickReleasedOrderLine orderLine : orderPickReleaseEvent.getOrderLines()) {
                final var reference = orderLine.getReference();
                final Optional<CustomerShipmentItem> itemOptional = getShipmentItem(reference);
                if (itemOptional.isPresent()) {
                    final var shipmentItem = itemOptional.get();
                    log.info("Changing status to RELEASED");
                    shipmentItem.setStatus(ShipmentItemStatus.RELEASED);
                    shipmentItem.setReleasedDate(orderLine.getReleasedDate());
                    shipmentItem.setReleasedQuantity(orderLine.getReleasedQuantity());
                    shipmentItem.setReleasedQuantity(shipmentItem.getQuantity() - orderLine.getReleasedQuantity());
                    shipmentItemRepository.save(shipmentItem);
                    updatedItems.add(shipmentItem);

                    sendCustomerOrderReportingEvent(shipmentItem);
                }
            }
        }
        return updatedItems;
    }

    private List<CustomerShipmentItem> handleOrderShippedEvent(final OrderShippedEvent shippedEvent) {
        final var updatedItems = new ArrayList<CustomerShipmentItem>();
        if (shippedEvent.getShipmentTrackingId() != null) {
            log.info("Order shipped event for shipmentTrackingId {}", shippedEvent.getShipmentTrackingId());
            for (OrderShippedEvent.ShippedOrderLine orderLine : shippedEvent.getOrderLines()) {
                final var reference = orderLine.getReference();
                final Optional<CustomerShipmentItem> itemOptional = getShipmentItem(reference);
                if (itemOptional.isPresent()) {
                    final var shipmentItem = itemOptional.get();
                    shipmentItem.setShippedQuantity(orderLine.getQuantity());
                    shipmentItem.setShippedDate(shippedEvent.getShippingDate());
                    shipmentItemRepository.save(shipmentItem);

                    if (StringUtils.isNotEmpty(shipmentItem.getTrackAndTrace()) && (StringUtils.isNotEmpty(shipmentItem.getSerialNumber()) || !itemHasSerialInformation(shipmentItem.getItemNumber()))) {

                        markAsShipped(shipmentItem);
                        sendShipmentUpdate(shipmentItem, updatedItems);

                        sendCustomerOrderReportingEvent(shipmentItem);

                    } else {
                        log.info("Not marking as shipped serial and tracking information is not complete: {}", shipmentItem);
                    }
                }
            }
        }
        return updatedItems;
    }

    private static void sendShipmentUpdate(final CustomerShipmentItem shipmentItem, final List<CustomerShipmentItem> updatedItems) {
        final var customerShipment = shipmentItem.getCustomerShipment();
        final var allItems = customerShipment.getItems();
        if (!customerShipment.isPartialDeliveryAllowed()) {
            if (allItems.stream().allMatch(item -> item.getStatus() == ShipmentItemStatus.SHIPPED)) {
                log.info("Partial shipment is not allowed, sending shipment update for all items");
                updatedItems.addAll(allItems);
            } else {
                log.info("Partial shipment is not allowed, not all items are shipped, not sending shipment update");
            }
        } else {
            updatedItems.add(shipmentItem);
        }
    }

    private void handleItemRemovedEvent(final ItemRemoveEvent itemRemoveEvent) {
        if (itemRemoveEvent.getRootReference() != null) {
            for (var item : itemRemoveEvent.getItems()) {
                final var reference = item.getReference();
                final Optional<CustomerShipmentItem> itemOptional = getShipmentItem(reference);
                if (itemOptional.isPresent()) {
                    final var shipmentItem = itemOptional.get();
                    markAsCollected(shipmentItem);
                }
            }
        }
    }

    private boolean itemHasSerialInformation(final String itemNumber) {
        var irisItem = stockServiceFacade.getItemDetailsByItemNumber(itemNumber);
        if (irisItem.isPresent()) {
            var itemDetails = irisItem.get();
            if (itemDetails.getItemSerialType() == ItemDetails.ItemSerialTypeEnum.NONE) {
                var irisItemByItemNumber = irisServiceFacade.getIrisItemByItemNumber(itemNumber);
                return irisItemByItemNumber.isPresent() && "Ja".equalsIgnoreCase(irisItemByItemNumber.get().getSerialNumber());
            }
            return itemDetails.getItemSerialType() != ItemDetails.ItemSerialTypeEnum.NONE;
        }
        return false;
    }

    private void markAsShipped(CustomerShipmentItem customerShipmentItem) {
        log.info("Changing status to SHIPPED");
        customerShipmentItem.setStatus(ShipmentItemStatus.SHIPPED);
        shipmentItemRepository.save(customerShipmentItem);
    }

    private void markAsCollected(CustomerShipmentItem customerShipmentItem) {
        log.info("Changing status to COLLECTED");
        customerShipmentItem.setStatus(ShipmentItemStatus.COLLECTED_IN_STORE);
        shipmentItemRepository.save(customerShipmentItem);
    }

    private List<CustomerShipmentItem> handleTrackAndTraceEvent(final OrderLineTrackAndTraceEvent trackAndTraceEvent) {
        final var updatedItems = new ArrayList<CustomerShipmentItem>();
        if (trackAndTraceEvent.getShipmentTrackingId() != null) {
            log.info("Track and trace info event for reference {}", trackAndTraceEvent.getReference());

            final var reference = trackAndTraceEvent.getReference();
            final Optional<CustomerShipmentItem> itemOptional = getShipmentItem(reference);
            if (itemOptional.isPresent()) {
                final var shipmentItem = itemOptional.get();
                shipmentItem.setTrackAndTrace(trackAndTraceEvent.getTrackAndTrace());
                shipmentItem.setShippedDate(trackAndTraceEvent.getShippedDate());
                shipmentItemRepository.save(shipmentItem);

                if (shipmentItem.getShippedQuantity() != null && (StringUtils.isNotEmpty(shipmentItem.getSerialNumber()) || !itemHasSerialInformation(shipmentItem.getItemNumber()))) {
                    markAsShipped(shipmentItem);
                    sendShipmentUpdate(shipmentItem, updatedItems);

                    sendCustomerOrderReportingEvent(shipmentItem);
                } else {
                    log.info("Not marking as shipped as shipment signal or serial information is not present: {}", shipmentItem);
                }

            }
        }
        return updatedItems;
    }

    private List<CustomerShipmentItem> handleSerialInfoEvent(final OrderLineSerialInfoEvent serialInfoEvent) {
        final var updatedItems = new ArrayList<CustomerShipmentItem>();
        if (serialInfoEvent.getShipmentTrackingId() != null) {
            log.info("Serial info event for reference {}", serialInfoEvent.getReference());

            final var reference = serialInfoEvent.getReference();
            final Optional<CustomerShipmentItem> itemOptional = getShipmentItem(reference);
            if (itemOptional.isPresent()) {
                final var shipmentItem = itemOptional.get();
                shipmentItem.setSerialNumber(serialInfoEvent.getSerialNumber());
                shipmentItemRepository.save(shipmentItem);

                if (shipmentItem.getShippedQuantity() != null && StringUtils.isNotEmpty(shipmentItem.getTrackAndTrace())) {
                    markAsShipped(shipmentItem);
                    sendShipmentUpdate(shipmentItem, updatedItems);

                    sendCustomerOrderReportingEvent(shipmentItem);

                } else {
                    log.info("Not marking as shipped as shipment signal or track and trace is not present: {}", shipmentItem);
                }
            }
        }
        return updatedItems;
    }

    private List<CustomerShipmentItem> handleOrderAcceptedEvent(final OrderAcceptedEvent orderAcceptedEvent) {
        final var updatedItems = new ArrayList<CustomerShipmentItem>();
        if (orderAcceptedEvent.getShipmentTrackingId() != null) {
            log.info("Order accepted event for shipmentTrackingId {}", orderAcceptedEvent.getShipmentTrackingId());
            for (OrderAcceptedEvent.AcceptedOrderLine orderLine : orderAcceptedEvent.getOrderLines()) {
                final var reference = orderLine.getReference();
                final Optional<CustomerShipmentItem> itemOptional = getShipmentItem(reference);
                if (itemOptional.isPresent()) {
                    final var shipmentItem = itemOptional.get();
                    log.info("Changing status to ACCEPTED");
                    shipmentItem.setStatus(ShipmentItemStatus.ACCEPTED);
                    shipmentItem.setDeliveryDate(orderLine.getDeliveryDate());
                    shipmentItemRepository.save(shipmentItem);
                    updatedItems.add(shipmentItem);

                    final var shipment = shipmentItem.getCustomerShipment();

                    if (shipment.getDeliveryMethod() == DeliveryMethod.HOME_DELIVERY) {

                        sendCustomerOrderReportingEvent(shipmentItem);

                    }
                }
            }
        }
        return updatedItems;
    }

    private List<CustomerShipmentItem> handleOrderFailedEvent(final OrderRejectedEvent orderRejectedEvent) {
        final var updatedItems = new ArrayList<CustomerShipmentItem>();
        if (orderRejectedEvent.getShipmentTrackingId() != null) {
            log.info("Order failed event for shipmentTrackingId {}", orderRejectedEvent.getShipmentTrackingId());
            for (OrderRejectedEvent.RejectedOrderLine orderLine : orderRejectedEvent.getOrderLines()) {
                final var reference = orderLine.getReference();
                final Optional<CustomerShipmentItem> itemOptional = getShipmentItem(reference);
                if (itemOptional.isPresent()) {
                    final var shipmentItem = itemOptional.get();
                    log.info("Changing status to FAILED");
                    shipmentItem.setStatus(ShipmentItemStatus.REJECTED);
                    shipmentItem.setError(orderLine.getError());
                    shipmentItemRepository.save(shipmentItem);
                    updatedItems.add(shipmentItem);

                    sendCustomerOrderReportingEvent(shipmentItem);

                }
            }
        }
        return updatedItems;
    }

    private void sendCustomerOrderReportingEvent(CustomerShipmentItem shipmentItem) {

        final var shipment = shipmentItem.getCustomerShipment();


            var irisOrderResponse = irisServiceFacade.getIrisOrderByReference(shipment.getShipmentReference());
            var requisitionNumber= irisOrderResponse!=null?irisOrderResponse.getRequisitionNumber(): null ;

        log.info("Building CustomerOrderReportingEvent for Order Event itemReference: {}, status: {}", shipmentItem.getReference(),shipmentItem.getStatus());

        CustomerOrderReportingEvent event = CustomerOrderReportingEvent.builder()
            .shipmentReference(shipment.getShipmentReference())
            .createdAt(shipment.getCreatedAt())
            .deliveryMethod(shipment.getDeliveryMethod().name())
            .quoteNumber(shipment.getQuoteNumber())
            .itemReference(shipmentItem.getReference())
            .itemNumber(shipmentItem.getItemNumber())
            .status(shipmentItem.getStatus().name())
            .requisitionNumber(String.valueOf(requisitionNumber))
            .deliveryDate(shipmentItem.getDeliveryDate() != null
                ? shipmentItem.getDeliveryDate().atTime(LocalTime.MAX)
                : null)
            .trackAndTrace(shipmentItem.getTrackAndTrace())
            .releasedDate(shipmentItem.getReleasedDate() != null
                ? shipmentItem.getReleasedDate().atStartOfDay()
                : null)
            .shippedDate(shipmentItem.getShippedDate() != null
                ? shipmentItem.getShippedDate().atStartOfDay()
                : null)
            .error(shipmentItem.getError())
            .serialNumber(shipmentItem.getSerialNumber())
            .build();

        log.info("Publishing CustomerOrderReportingEvent to AccountingService event {}", event);

        kafkaTemplate.send(ACCOUNTING_KAFKA_TOPIC, event);

        log.info("Successfully published CustomerOrderReportingEvent to topic: {} for itemReference: {}", ACCOUNTING_KAFKA_TOPIC, shipmentItem.getReference());


    }

    private void publishUpdatedShipment(final List<CustomerShipmentItem> updatedItems) throws InputErrorException {
        final var shipment = updatedItems.get(0).getCustomerShipment();
        if (StringUtils.isNotEmpty(shipment.getCallbackUrl())) {

            final List<CustomerShipmentItemUpdate> itemUpdates = new ArrayList<>();

            for (CustomerShipmentItem item : updatedItems) {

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

    @NotNull
    private Optional<CustomerShipmentItem> getShipmentItem(final String reference) {
        log.info("Finding ShipmentItem for reference {}", reference);
        final var shipmentItem = shipmentItemRepository.findById(reference);
        if (shipmentItem.isEmpty()) {
            log.warn("Found no ShipmentItem with reference {}", reference);
        }
        return shipmentItem;
    }


}
