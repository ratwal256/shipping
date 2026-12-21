package dk.nuuday.smrbo.shipping.services.events;

import dk.nuuday.smrbo.events.AbstractShipmentEvent;
import dk.nuuday.smrbo.events.OrderAcceptedEvent;
import dk.nuuday.smrbo.events.OrderLineDelayedEvent;
import dk.nuuday.smrbo.events.OrderLineSerialInfoEvent;
import dk.nuuday.smrbo.events.OrderLineTrackAndTraceEvent;
import dk.nuuday.smrbo.events.OrderRejectedEvent;
import dk.nuuday.smrbo.events.OrderShippedEvent;
import dk.nuuday.smrbo.events.ShipmentStatusSubscriptionRequest;
import dk.nuuday.smrbo.events.ShipmentUpdatedEvent;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.model.stock.ItemDetails;
import dk.nuuday.smrbo.shipping.entities.Shipment;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItem;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItemShipment;
import dk.nuuday.smrbo.shipping.model.ShipmentType;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.model.shipment.create.Courier;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import dk.nuuday.smrbo.shipping.repositories.ShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderRepository;
import dk.nuuday.smrbo.shipping.services.FrontendNotifierService;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreOrderEventReceiverService {
    private final StoreOrderRepository storeOrderRepository;
    private final StoreOrderItemRepository storeOrderItemRepository;
    private final ShipmentRepository shipmentRepository;
    private final StoreOrderItemShipmentRepository storeOrderItemShipmentRepository;
    private final EventPublisherService eventPublisherService;
    private final FrontendNotifierService frontendNotifierService;
    private final StockServiceFacade stockServiceFacade;

    public void receiveEvents(AbstractShipmentEvent event) {
        if (CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name().equals(event.getOrderType())) {

            if (event instanceof OrderAcceptedEvent orderAcceptedEvent) {
                handleStoreOrderAcceptedEvent(orderAcceptedEvent);
            } else if (event instanceof OrderRejectedEvent orderRejectedEvent) {
                handleStoreOrderRejectedEvent(orderRejectedEvent);
            } else if (event instanceof OrderShippedEvent orderShippedEvent) {
                handleStoreOrderShippedEvent(orderShippedEvent);
            } else if (event instanceof OrderLineSerialInfoEvent serialInfoEvent) {
                handleStoreOrderSerialInfoEvent(serialInfoEvent);
            } else if (event instanceof OrderLineTrackAndTraceEvent trackAndTraceEvent) {
                handleStoreOrderTrackAndTraceEvent(trackAndTraceEvent);
            } else if (event instanceof OrderLineDelayedEvent orderLineDelayedEvent) {
                handleStoreOrderDelayedEvent(orderLineDelayedEvent);
            }
        }
    }

    private void handleStoreOrderShippedEvent(final OrderShippedEvent orderShippedEvent) {
        var storeOrder = storeOrderRepository.findStoreOrderByReference(orderShippedEvent.getShipmentTrackingId());

        for (var orderLine : orderShippedEvent.getOrderLines()) {
            var itemOptional = storeOrder.getItems().stream().filter(it -> it.getReference().equals(orderLine.getReference())).findFirst();
            if (itemOptional.isPresent()) {
                var storeOrderItem = itemOptional.get();

                var storeOrderItemShipment = storeOrderItemShipmentRepository.findStoreOrderItemShipmentForOrderShipped(storeOrderItem);

                final var alreadyShippedQuantity = storeOrderItem.getQuantityShipped();

                if (storeOrderItemShipment == null) {
                    storeOrderItemShipment = StoreOrderItemShipment.builder()
                        .storeOrderItem(storeOrderItem)
                        .quantity(orderLine.getQuantity() - alreadyShippedQuantity)
                        .build();

                    log.info("Created StoreOrderItemShipment {} without shipment and store order item {}", storeOrderItemShipment, storeOrderItem);
                }

                storeOrderItemShipment.setQuantity(orderLine.getQuantity() - alreadyShippedQuantity);

                storeOrderItemShipmentRepository.save(storeOrderItemShipment);
                log.info("Added Quantity {} to StoreOrderItemShipment {}", orderLine.getQuantity(), storeOrderItemShipment.getId());

                storeOrderItem.setStatus(ShipmentItemStatus.SHIPPED);
                //storeOrderItem.setQuantityShipped(orderLine.getQuantity());
                storeOrderItemRepository.save(storeOrderItem);
            }
        }
    }

    private void handleStoreOrderSerialInfoEvent(final OrderLineSerialInfoEvent serialInfoEvent) {
        var storeOrder = storeOrderRepository.findStoreOrderByReference(serialInfoEvent.getShipmentTrackingId());
        var itemOptional = storeOrder.getItems().stream().filter(it ->
            it.getReference().equals(serialInfoEvent.getReference())).findFirst();

        if (itemOptional.isPresent()) {
            var storeOrderItem = itemOptional.get();

            var itemDetails = stockServiceFacade.getItemDetailsByItemNumber(storeOrderItem.getItemNumber());
            if (itemDetails.isPresent() && itemDetails.get().getItemSerialType() == ItemDetails.ItemSerialTypeEnum.NONE) {
                log.warn("Received serial number {} for item {} which is not a serial item", serialInfoEvent.getSerialNumber(), storeOrderItem.getItemNumber());
                return;
            }

            var storeOrderItemShipments = storeOrderItemShipmentRepository.findStoreOrderItemShipmentForSerialAdd(storeOrderItem);

            var storeOrderItemShipment = storeOrderItemShipments.isEmpty() ? createStoreOrderItemShipment(storeOrderItem) : storeOrderItemShipments.get(0);

            if (storeOrderItemShipment.getSerialNumbers() == null) {
                storeOrderItemShipment.setSerialNumbers(new ArrayList<>());
            }

            storeOrderItemShipment.getSerialNumbers().add(serialInfoEvent.getSerialNumber());
            storeOrderItemShipmentRepository.save(storeOrderItemShipment);
            log.info("Added serialNumber {} to StoreOrderItemShipment {}", serialInfoEvent.getSerialNumber(), storeOrderItemShipment.getId());
        }
    }

    private StoreOrderItemShipment createStoreOrderItemShipment(StoreOrderItem storeOrderItem) {
        log.info("Created StoreOrderItemShipment without shipment and store order item {}", storeOrderItem);
        return StoreOrderItemShipment.builder()
            .storeOrderItem(storeOrderItem)
            .build();
    }

    private void handleStoreOrderTrackAndTraceEvent(final OrderLineTrackAndTraceEvent trackAndTraceEvent) {
        var storeOrder = storeOrderRepository.findStoreOrderByReference(trackAndTraceEvent.getShipmentTrackingId());

        var shipment = shipmentRepository.findShipmentByTrackingNumber(trackAndTraceEvent.getTrackAndTrace());
        if (shipment == null) {

            var storeOrderItem = storeOrder.getItems().stream().filter(item -> item.getReference().equals(trackAndTraceEvent.getReference())).findFirst().orElseThrow();

            shipment = Shipment.builder()
                .storeId(storeOrder.getStoreId())
                .trackingNumber(trackAndTraceEvent.getTrackAndTrace())
                .type(ShipmentType.FROM_WAREHOUSE)
                .status(StoreShipmentStatus.CREATED)
                .courier(Courier.POSTNORD)
                .shippedDate(trackAndTraceEvent.getShippedDate())
                .expectedDeliveryDate(storeOrderItem.getExpectedDeliveryDate())
                .build();
            shipmentRepository.save(shipment);
            log.info("Created a new shipment {} for tracking number {}", shipment.getId(), shipment.getTrackingNumber());
            eventPublisherService.subscribeToPostnordTrackAndTrace(ShipmentStatusSubscriptionRequest
                .builder()
                .trackingNumber(shipment.getTrackingNumber())
                .build());
            log.info("Subscribe to postnord service for tracking number {}", shipment.getTrackingNumber());
        }

        var itemOptional = storeOrder.getItems().stream().filter(it ->
            it.getReference().equals(trackAndTraceEvent.getReference())).findFirst();

        if (itemOptional.isPresent()) {
            var storeOrderItem = itemOptional.get();

            var storeOrderItemShipment = storeOrderItemShipmentRepository.findStoreOrderItemShipmentForShipment(storeOrderItem);

            if (storeOrderItemShipment == null) {
                storeOrderItemShipment = StoreOrderItemShipment.builder()
                    .shipment(shipment)
                    .storeOrderItem(storeOrderItem)
                    .shippedQuantity(trackAndTraceEvent.getQuantity())
                    .quantity(trackAndTraceEvent.getQuantity())
                    .build();
                storeOrderItemShipmentRepository.save(storeOrderItemShipment);
                log.info("Created link between shipment {} and store order item {} via {}", shipment.getId(), storeOrderItem, storeOrderItemShipment);

            } else if (storeOrderItemShipment.getShipment() == null) {
                storeOrderItemShipment.setShipment(shipment);
                storeOrderItemShipment.setShippedQuantity(trackAndTraceEvent.getQuantity());
                storeOrderItemShipment.setQuantity(trackAndTraceEvent.getQuantity());
                storeOrderItemShipmentRepository.save(storeOrderItemShipment);
                log.info("Updating link to shipment shipment {} on order item {} via {}", shipment.getId(), storeOrderItem, storeOrderItemShipment);
            }

            storeOrderItem.setQuantityShipped(
                (storeOrderItem.getQuantityShipped() != null ? storeOrderItem.getQuantityShipped() : 0)
                    + trackAndTraceEvent.getQuantity()
            );
            storeOrderItemRepository.save(storeOrderItem);

            final var itemDetails = stockServiceFacade.getItemDetailsByItemNumber(storeOrderItem.getItemNumber());
            if (itemDetails.isPresent() && itemDetails.get().getItemSerialType() != ItemDetails.ItemSerialTypeEnum.NONE) {
                distributeSerialNumbersBetweenShipments(storeOrderItem);
            }
        }
    }

    private void distributeSerialNumbersBetweenShipments(final StoreOrderItem storeOrderItem) {
        log.info("Distributing serials for StoreOrderItem {}", storeOrderItem.getReference());
        final var shipments = storeOrderItemShipmentRepository.findStoreOrderItemShipmentFromStoreOrderItem(storeOrderItem);

        final var receivedSerials = shipments.stream()
            .filter(it -> it.getShipment() != null && it.getReceivedSerialNumbers() != null)
            .map(StoreOrderItemShipment::getReceivedSerialNumbers)
            .flatMap(Collection::stream)
            .toList();

        final var pendingSerials = shipments.stream()
            .filter(it -> it.getSerialNumbers() != null && it.getQuantity() != null && it.getQuantity() != it.getSerialNumbers().size())
            .map(StoreOrderItemShipment::getSerialNumbers)
            .flatMap(Collection::stream)
            .filter(it -> !receivedSerials.contains(it))
            .collect(Collectors.toCollection(ArrayDeque::new));

        if (pendingSerials.isEmpty()) {
            log.info("No pending serials to distribute");
            return;
        }

        final var shippedQuantity = shipments.stream()
            .filter(it -> it.getShipment() != null)
            .mapToInt(StoreOrderItemShipment::getShippedQuantity).sum();

        if (shippedQuantity < pendingSerials.size()) {
            log.info("We dont yet have enough shipped items to distribute serials. Shipped {} serials {}", shippedQuantity, pendingSerials.size());
            return;
        }

        for (final StoreOrderItemShipment itemShipment : shipments) {
            if (itemShipment.getSerialNumbers() == null || itemShipment.getSerialNumbers().size() != itemShipment.getQuantity()) {
                log.info("StoreOrderItemShipment {} has quantity {} and serials {}", itemShipment.getId(), itemShipment.getQuantity(), itemShipment.getSerialNumbers());

                if (itemShipment.getSerialNumbers() == null) {
                    itemShipment.setSerialNumbers(new ArrayList<>());
                } else {
                    itemShipment.getSerialNumbers().clear();
                }

                for (int i = 0; i < itemShipment.getQuantity(); i++) {
                    if (!pendingSerials.isEmpty()) {
                        final var serialNo = pendingSerials.removeFirst();
                        itemShipment.getSerialNumbers().add(serialNo);
                    }
                }

                storeOrderItemShipmentRepository.save(itemShipment);
                log.info("Distributed serials to StoreOrderItemShipment {} with serials {}", itemShipment.getId(), itemShipment.getSerialNumbers());
            }
        }
    }

    private void handleStoreOrderDelayedEvent(final OrderLineDelayedEvent orderLineDelayedEvent) {
        var storeOrder = storeOrderRepository.findStoreOrderByReference(orderLineDelayedEvent.getShipmentTrackingId());

        var itemOptional = storeOrder.getItems().stream().filter(it ->
            it.getReference().equals(orderLineDelayedEvent.getReference())).findFirst();

        if (itemOptional.isPresent()) {
            var orderItem = itemOptional.get();
            orderItem.setExpectedDeliveryDate(orderLineDelayedEvent.getNewDeliveryDate());
            orderItem.setStatus(ShipmentItemStatus.DELAYED);
            storeOrderItemRepository.save(orderItem);
        }
    }

    private void handleStoreOrderAcceptedEvent(final OrderAcceptedEvent orderAcceptedEvent) {
        var storeOrder = storeOrderRepository.findStoreOrderByReference(orderAcceptedEvent.getShipmentTrackingId());
        storeOrder.setRequisitionNumber(orderAcceptedEvent.getRequisitionNumber());

        for (var orderLine : orderAcceptedEvent.getOrderLines()) {
            var itemOptional = storeOrder.getItems().stream().filter(it -> it.getReference().equals(orderLine.getReference())).findFirst();
            if (itemOptional.isPresent()) {
                var orderItem = itemOptional.get();
                orderItem.setExpectedDeliveryDate(orderLine.getDeliveryDate());
                orderItem.setStatus(ShipmentItemStatus.ACCEPTED);
                storeOrderItemRepository.save(orderItem);
            }
        }
    }

    private void handleStoreOrderRejectedEvent(final OrderRejectedEvent orderRejectedEvent) {
        var storeOrder = storeOrderRepository.findStoreOrderByReference(orderRejectedEvent.getShipmentTrackingId());

        for (var orderLine : orderRejectedEvent.getOrderLines()) {
            var itemOptional = storeOrder.getItems().stream().filter(it -> it.getReference().equals(orderLine.getReference())).findFirst();
            if (itemOptional.isPresent()) {
                var orderItem = itemOptional.get();
                orderItem.setError(orderLine.getError());
                orderItem.setStatus(ShipmentItemStatus.REJECTED);
                storeOrderItemRepository.save(orderItem);
            }
        }
    }

    public void receiveEvents(ShipmentUpdatedEvent event) {
        var shipment = shipmentRepository.findShipmentByTrackingNumber(event.getTrackingNumber());

        if (shipment == null) {
            log.warn("Did not find a shipment with tracking number {}", event.getTrackingNumber());
            return;
        }

        if (shipment.getStatus() == StoreShipmentStatus.COMPLETED) {
            log.warn("Shipment id {} is already completed", event.getTrackingNumber());
            return;
        }

        StoreShipmentStatus status = switch (event.getLastUpdatedStatus()) {
            case "INFORMED", "CREATED" -> StoreShipmentStatus.CREATED;
            case "EN_ROUTE", "DELAYED" -> StoreShipmentStatus.IN_TRANSIT;
            case "DELIVERED" -> StoreShipmentStatus.DELIVERED;
            case "RETURNED" -> StoreShipmentStatus.RETURNED_TO_SENDER;
            default -> null;
        };

        if (status != null) {
            shipment.setStatus(status);
            if (event.getDeliveryDate() != null) {
                shipment.setExpectedDeliveryDate(event.getDeliveryDate().toLocalDate());
            }
            shipmentRepository.save(shipment);
            if (shipment.getStoreId() != null) {
                frontendNotifierService.sendWorkTasksNotification(shipment.getStoreId());
            }
            log.info("Shipment id {} updated with status {}", event.getTrackingNumber(), event.getLastUpdatedStatus());
        } else {
            log.error("Unhandled status {} for shipment id {}", event.getLastUpdatedStatus(), event.getTrackingNumber());
        }
    }
}
