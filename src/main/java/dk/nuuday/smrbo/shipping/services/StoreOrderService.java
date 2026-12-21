package dk.nuuday.smrbo.shipping.services;


import dk.nuuday.smrbo.model.iris.ChargeAccount;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.model.iris.CustomerDetails;
import dk.nuuday.smrbo.model.iris.DeliveryDetails;
import dk.nuuday.smrbo.model.iris.OrderLine;
import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.shipping.entities.StoreOrder;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItem;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItemShipment;
import dk.nuuday.smrbo.shipping.model.basket.ItemQuantity;
import dk.nuuday.smrbo.shipping.model.ordering.Order;
import dk.nuuday.smrbo.shipping.model.ordering.OrderItem;
import dk.nuuday.smrbo.shipping.model.ordering.OrderItemPendingShipment;
import dk.nuuday.smrbo.shipping.model.ordering.OrderItemShipment;
import dk.nuuday.smrbo.shipping.model.ordering.OrderStatus;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderRepository;
import dk.nuuday.smrbo.shipping.services.facade.IrisServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StoreServiceFacade;
import dk.nuuday.smrbo.shipping.utils.SerialDetailUtils;
import jakarta.annotation.Nonnull;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus.CREATED;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreOrderService {
    private final StoreOrderRepository storeOrderRepository;
    private final StoreOrderItemShipmentRepository storeOrderItemShipmentRepository;
    private final StoreServiceFacade storeServiceFacade;
    private final StoreOrderItemRepository storeOrderItemRepository;
    private final IrisServiceFacade irisServiceFacade;

    public Page<StoreOrder> getOrderHistory(final Integer storeId,
                                            final LocalDate fromDate,
                                            final LocalDate toDate,
                                            final String searchInput, final Integer page,
                                            final Integer size,
                                            final Sort.Direction sortDirection) {

        final PageRequest pageRequest = PageRequest.of(page, size, sortDirection, "createdAt");
        return storeOrderRepository.getOrderHistory(storeId, searchInput, fromDate, toDate, pageRequest);
    }

    public Optional<Order> getOrder(final String orderId) {
        final var storeOrder = storeOrderRepository.findById(orderId);
        return storeOrder.map(order -> buildOrder(order, true));
    }

    public Order buildOrder(final StoreOrder storeOrder, final boolean includeShipments) {

        final var store = storeServiceFacade.getStore(storeOrder.getStoreId());
        final var storeName = store.map(StoreDetails::getName).orElse("Unknown store");

        final var order = Order.builder()
            .storeId(storeOrder.getStoreId())
            .storeName(storeName)
            .orderId(storeOrder.getReference())
            .orderDate(storeOrder.getCreatedAt().toLocalDate())
            .requisitionNumber(storeOrder.getRequisitionNumber())
            .storeId(storeOrder.getStoreId())
            .status(storeOrder.getRequisitionNumber() == null ? OrderStatus.CREATED : OrderStatus.ACCEPTED)
            .build();

        for (StoreOrderItem storeOrderItem : storeOrder.getItems()) {
            final var quantity = ItemQuantity.builder()
                .manual(storeOrderItem.getManualQuantity())
                .automatic(storeOrderItem.getAutomaticQuantity())
                .headQuarter(storeOrderItem.getHeadquarterQuantity())
                .build();

            final var orderItem = OrderItem.builder()
                .itemNumber(storeOrderItem.getItemNumber())
                .quantity(quantity)
                .description(storeOrderItem.getDescription())
                .createdBy(storeOrderItem.getCreatedBy())
                .itemsShipped(storeOrderItem.getQuantityShipped())
                .status(storeOrderItem.getStatus())
                .error(storeOrderItem.getError())
                .build();

            if (includeShipments) {
                final var itemShipments = storeOrderItemShipmentRepository.findStoreOrderItemShipmentFromStoreOrderItem(storeOrderItem);
                final var shipments = new ArrayList<OrderItemShipment>();
                for (StoreOrderItemShipment itemShipment : itemShipments) {
                    final var shipment = itemShipment.getShipment();
                    shipments.add(OrderItemShipment.builder()
                        .trackingNumber(shipment != null ? shipment.getTrackingNumber() : null)
                        .status(shipment != null ? shipment.getStatus() : CREATED)
                        .quantity(itemShipment.getQuantity() != null ? itemShipment.getQuantity() : 0)
                        .serialDetails(itemShipment.getSerialNumbers().stream().map(SerialDetailUtils::getSerialDetails).toList())
                        .build());
                }

                orderItem.setShipments(shipments);
            }

            order.getItems().add(orderItem);
        }

        order.setItemCount(order.getItems().stream().map(OrderItem::getQuantity).mapToInt(ItemQuantity::getTotal).sum());
        order.setItemsShipped(order.getItems().stream().mapToInt(OrderItem::getItemsShipped).sum());

        return order;
    }

    public List<OrderItemPendingShipment> getOrderItemsPendingShipment(@Nonnull Integer storeId) {

        final var storeOrderItems = storeOrderItemRepository.findStoreOrderItemsNotShipped(storeId);

        return storeOrderItems.stream().map(storeOrderItem -> OrderItemPendingShipment.builder()
            .itemNumber(storeOrderItem.getItemNumber())
            .description(storeOrderItem.getDescription())
            .quantity(storeOrderItem.getQuantity())
            .itemsShipped(storeOrderItem.getQuantityShipped())
            .itemsMissing(storeOrderItem.getQuantity() - storeOrderItem.getQuantityShipped())
            .requisitionNumber(storeOrderItem.getStoreOrder().getRequisitionNumber())
            .expectedDeliveryDate(storeOrderItem.getExpectedDeliveryDate())
            .build()).toList();
    }

    public List<Map<String, Object>> getActiveOrderItems(@Nonnull Integer storeId, @Nonnull String itemNumber) {
        final List<String> activeStatuses = List.of("CREATED", "ACCEPTED", "DELAYED", "RELEASED", "RESERVED");

        final List<Object[]> results = storeOrderItemRepository.findActiveOrderItemsByStoreAndItem(storeId, itemNumber, activeStatuses);

        return results.stream().map(row -> {
            final String storeOrder = (String) row[0];
            final Integer requisitionNumber = (Integer) row[1];
            final String itemNum = (String) row[2];
            final Integer quantity = (Integer) row[3];
            final LocalDateTime createdAt = ((Timestamp) row[4]).toLocalDateTime();
            final String status = (String) row[5];

            final Map<String, Object> item = new HashMap<>();
            item.put("storeOrder", storeOrder);
            item.put("requisitionNumber", requisitionNumber);
            item.put("itemNumber", itemNum);
            item.put("quantity", quantity);
            item.put("createdAt", createdAt);
            item.put("status" , status );

            return item;
        }).toList();
    }

    public void retryStoreOrder(@Valid List<String> storeOrderReferences) throws InputErrorException {

        log.info("Retry Store order with references {}", storeOrderReferences);

        var storeOrderList = storeOrderRepository.findByReferenceIn(storeOrderReferences);

        var missing = storeOrderReferences.stream()
            .filter(ref -> storeOrderList.stream().noneMatch(o -> o.getReference().equals(ref)))
            .toList();

        if (!missing.isEmpty()) {
            throw new InputErrorException("A Store order does not exist with reference(s): " + missing);
        }

        for (var storeOrder : storeOrderList) {

            List<StoreOrderItem> items = storeOrder.getItems();

            var retryItem = items.stream().filter(i -> i.getStatus().equals(ShipmentItemStatus.REJECTED)).toList();

            if (retryItem.isEmpty()) {
                log.info("There is no item order in Rejected state for store order reference  {}", storeOrder.getReference());
            } else {


                log.info("retry order for store id {}", storeOrder.getStoreId());

                final var store = storeServiceFacade.getStore(storeOrder.getStoreId()).orElse(null);
                if (store == null || store.getIrisLocationId() == null || store.getIrisLocationId() == 0) {
                    log.error("The store {} does not exist or has no IRIS location, remove basket", storeOrder.getStoreId());
                    continue;
                }

                final var deliveryDetails = new DeliveryDetails()
                    .courier(DeliveryDetails.CourierEnum.POSTNORD)
                    .locationNumber(store.getIrisLocationId())
                    .partialDeliveryAllowed(true)
                    .deliveryMethod(DeliveryDetails.DeliveryMethodEnum.BUSINESS_PARCEL);

                var chargeAccount = new ChargeAccount()
                    .activity(921000)
                    .financialCode(store.getAoId())
                    .geographicalCode("000000")
                    .productService("000000")
                    .projectNumber("00000")
                    .typeOfWork(0);

                List<OrderLine> orderLines = new ArrayList<>();

                for (var item : retryItem) {
                    if (item.getQuantity() > 0) {
                        final var reference = item.getReference(); // UUID.randomUUID().toString();

                        final var quantity = item.getQuantity();

                        orderLines.add(new OrderLine()
                            .deliveryDate(LocalDate.now())
                            .reference(reference)
                            .itemNumber(item.getItemNumber())
                            .quantity(quantity)
                            .chargeAccount(chargeAccount)
                        );
                    }
                }

                final var customerDetails = new CustomerDetails()
                    .email(store.getEmail())
                    .mobileNumber(store.getPhone().replace(" ", ""));

                final var orderReference = storeOrder.getReference();

                final var createOrderRequest = new CreateOrderRequest()
                    .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER)
                    .reference(orderReference)
                    .deliveryDetails(deliveryDetails)
                    .customerDetails(customerDetails)
                    .orderLines(orderLines)
                    .serviceNumber(store.getIrisServiceId())
                    .retryFlag(true);

                var result = irisServiceFacade.createOrder(createOrderRequest);
                log.info("Result of create order: {}", result);

                for (var item : retryItem) {
                    item.setStatus(ShipmentItemStatus.CREATED);
                    item.setError(null);
                    storeOrderItemRepository.save(item);
                }
            }
        }
    }
}
