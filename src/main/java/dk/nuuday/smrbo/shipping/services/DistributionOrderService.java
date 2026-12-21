package dk.nuuday.smrbo.shipping.services;

import dk.nuuday.smrbo.model.stock.UnitDetails;
import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.entities.DistributionOrder;
import dk.nuuday.smrbo.shipping.entities.DistributionOrderValue;
import dk.nuuday.smrbo.shipping.mappers.DistributionOrderMapper;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyType;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderCreateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderListResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderStatus;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderUpdateRequest;
import dk.nuuday.smrbo.shipping.repositories.DistributionKeyRepository;
import dk.nuuday.smrbo.shipping.repositories.DistributionOrderRepository;
import dk.nuuday.smrbo.shipping.repositories.DistributionOrderValueRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemShipmentRepository;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StoreServiceFacade;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static dk.nuuday.smrbo.shipping.model.basket.BasketItemType.DISTRIBUTION_ORDER;

@Service
@Slf4j
@RequiredArgsConstructor
public class DistributionOrderService {
    private final Tracer tracer;
    private final DistributionOrderRepository distributionOrderRepository;
    private final StockServiceFacade stockServiceFacade;
    private final StoreServiceFacade storeServiceFacade;
    private final DistributionKeyRepository distributionKeyRepository;
    private final DistributionOrderMapper distributionOrderMapper;
    private final DistributionOrderValueRepository distributionOrderValueRepository;
    private final BasketService basketService;
    private final StoreOrderItemShipmentRepository storeOrderItemShipmentRepository;

    public DistributionOrderListResponse listDistributionOrders(@Nullable final String searchInput,
                                                                @Nullable final String itemGroupId,
                                                                @Nullable final LocalDate fromDate,
                                                                @Nullable final LocalDate toDate,
                                                                @Nonnull final Integer page,
                                                                @Nonnull final Integer size) {

        final PageRequest pageRequest = PageRequest.of(page, size);

        final var results = distributionOrderRepository.getDistributionOrders(searchInput, itemGroupId, fromDate, toDate, pageRequest);
        final var stores = storeServiceFacade.getStores();

        return DistributionOrderListResponse.builder()
            .distributionOrders(results.getContent().stream().map(order -> distributionOrderMapper.mapDistributionOrderDetails(order, stores, Collections.emptyList(), null, null, false)).toList())
            .pageNumber(results.getNumber())
            .totalNumberOfItems(results.getTotalElements())
            .totalNumberOfPages(results.getTotalPages())
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Returning distribution orders")
            .build();
    }

    public DistributionOrderResponse createDistributionOrder(final DistributionOrderCreateRequest createRequest) throws InputErrorException {

        final var itemDetails = stockServiceFacade.getItemDetailsByItemNumber(createRequest.getItemNumber());
        if (itemDetails.isEmpty()) {
            throw new InputErrorException("Item number " + createRequest.getItemNumber() + " not found");
        }

        final var distributionKey = distributionKeyRepository.findById(createRequest.getDistributionKeyId())
            .orElseThrow(() -> new InputErrorException("Distribution key not found"));

        if (distributionKey.getType() != DistributionKeyType.STORE) {
            throw new InputErrorException("Distribution key must be of type STORE");
        }

        Integer quantity = createRequest.getQuantity();
        final var distributionOrder = DistributionOrder.builder()
            .distributionKey(distributionKey)
            .orderDate(createRequest.getOrderDate())
            .requestedDeliveryDate(createRequest.getRequestedDeliveryDate())
            .deductSellableStock(createRequest.isDeductSellableStock())
            .quantity(quantity)
            .itemNumber(createRequest.getItemNumber())
            .itemDescription(itemDetails.get().getDescription())
            .itemGroupId(itemDetails.get().getItemGroup())
            .status(DistributionOrderStatus.OPEN)
            .build();

        distributionOrderRepository.save(distributionOrder);

        updateDistributionKeyValues(distributionOrder);

        final var stores = storeServiceFacade.getStores();

        final var storeIds = stores.stream().map(StoreDetails::getAoId).toList();
        final var itemNumber = distributionOrder.getItemNumber();
        final var minimumStockLevels = stockServiceFacade.getMinimumStockLevels(storeIds, List.of(itemNumber));
        final var itemsEnRoute = storeOrderItemShipmentRepository.findAllItemsEnRoute(storeIds, List.of(itemNumber));
        final var sellableItems = stockServiceFacade.getLocalStoreItems(itemNumber, UnitDetails.StatusTypeEnum.SELLABLE);

        return DistributionOrderResponse.builder()
            .distributionOrder(distributionOrderMapper.mapDistributionOrderDetails(distributionOrder, stores, minimumStockLevels, itemsEnRoute, sellableItems, true))
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Created distribution order")
            .build();
    }

    public DistributionOrderResponse getDistributionOrder(@NotNull Long id) throws InputErrorException {
        final var distributionOrder = requireOne(id);

        final var stores = storeServiceFacade.getStores();

        final var storeIds = stores.stream().map(StoreDetails::getAoId).toList();
        String itemNumber = distributionOrder.getItemNumber();
        final var minimumStockLevels = stockServiceFacade.getMinimumStockLevels(storeIds, List.of(itemNumber));
        final var itemsEnRoute = storeOrderItemShipmentRepository.findAllItemsEnRoute(storeIds, List.of(itemNumber));
        final var sellableItems = stockServiceFacade.getLocalStoreItems(itemNumber, UnitDetails.StatusTypeEnum.SELLABLE);

        return DistributionOrderResponse.builder()
            .distributionOrder(distributionOrderMapper.mapDistributionOrderDetails(distributionOrder, stores, minimumStockLevels, itemsEnRoute, sellableItems, true))
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Returning distribution order")
            .build();
    }

    private DistributionOrder requireOne(Long id) throws InputErrorException {
        return distributionOrderRepository.findById(id)
            .orElseThrow(() -> new InputErrorException("Distribution order not found"));
    }

    public DistributionOrderResponse updateDistributionOrder(Long id, final DistributionOrderUpdateRequest updateRequest) throws InputErrorException {
        final var distributionOrder = requireOne(id);

        final var itemNumber = distributionOrder.getItemNumber();
        if (updateRequest.getItemNumber() != null && !updateRequest.getItemNumber().equals(itemNumber)) {
            log.info("Updating item number from {} to {}", itemNumber, updateRequest.getItemNumber());
            final var itemDetails = stockServiceFacade.getItemDetailsByItemNumber(updateRequest.getItemNumber());
            if (itemDetails.isEmpty()) {
                throw new InputErrorException("Item number " + updateRequest.getItemNumber() + " not found");
            }

            distributionOrder.setItemNumber(updateRequest.getItemNumber());
            distributionOrder.setItemDescription(itemDetails.get().getDescription());
            distributionOrder.setItemGroupId(itemDetails.get().getItemGroup());
        }

        boolean updateDistributionKeyValues = false;
        if (updateRequest.getQuantity() != null && !updateRequest.getQuantity().equals(distributionOrder.getQuantity())) {
            log.info("Updating quantity from {} to {}", distributionOrder.getQuantity(), updateRequest.getQuantity());
            distributionOrder.setQuantity(updateRequest.getQuantity());
            updateDistributionKeyValues = true;
        }

        if (updateRequest.getDistributionKeyId() != null && !updateRequest.getDistributionKeyId().equals(distributionOrder.getDistributionKey().getId())) {
            log.info("Updating distribution key from {} to {}", distributionOrder.getDistributionKey().getId(), updateRequest.getDistributionKeyId());
            final var distributionKey = distributionKeyRepository.findById(updateRequest.getDistributionKeyId())
                .orElseThrow(() -> new InputErrorException("Distribution key not found"));

            if (distributionKey.getType() != DistributionKeyType.STORE) {
                throw new InputErrorException("Distribution key must be of type STORE");
            }

            distributionOrder.setDistributionKey(distributionKey);
            updateDistributionKeyValues = true;
        }

        if (updateDistributionKeyValues) {
            updateDistributionKeyValues(distributionOrder);
        } else if (updateRequest.getStoreValues() != null && !updateRequest.getStoreValues().isEmpty()) {
            updateManualDistributionKeyValues(updateRequest, distributionOrder);
        }

        distributionOrder.setOrderDate(updateRequest.getOrderDate());
        distributionOrder.setRequestedDeliveryDate(updateRequest.getRequestedDeliveryDate());

        if (updateRequest.getDeductSellableStock() != null) {
            distributionOrder.setDeductSellableStock(updateRequest.getDeductSellableStock());
        }

        distributionOrderRepository.save(distributionOrder);

        final var stores = storeServiceFacade.getStores();

        final var storeIds = stores.stream().map(StoreDetails::getAoId).toList();
        final var minimumStockLevels = stockServiceFacade.getMinimumStockLevels(storeIds, List.of(itemNumber));
        final var itemsEnRoute = storeOrderItemShipmentRepository.findAllItemsEnRoute(storeIds, List.of(itemNumber));
        final var sellableItems = stockServiceFacade.getLocalStoreItems(itemNumber, UnitDetails.StatusTypeEnum.SELLABLE);

        return DistributionOrderResponse.builder()
            .distributionOrder(distributionOrderMapper.mapDistributionOrderDetails(distributionOrder, stores, minimumStockLevels, itemsEnRoute, sellableItems, true))
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Updated distribution order")
            .build();
    }

    private void updateManualDistributionKeyValues(DistributionOrderUpdateRequest updateRequest, DistributionOrder distributionOrder) {
        log.info("Updating store values {}", updateRequest.getStoreValues());
        for (final var storeValue : updateRequest.getStoreValues()) {
            final var existingValue = distributionOrder.getDistributionOrderValues().stream()
                .filter(it -> it.getStoreId().equals(storeValue.getStoreId()))
                .findFirst();

            Integer distributionQuantity = storeValue.getDistributionQuantity() != null ? storeValue.getDistributionQuantity() : 0;
            if (existingValue.isPresent()) {
                existingValue.get().setQuantity(distributionQuantity);
                distributionOrderValueRepository.save(existingValue.get());
            } else {
                DistributionOrderValue distributionOrderValue = DistributionOrderValue.builder()
                    .distributionOrder(distributionOrder)
                    .storeId(storeValue.getStoreId())
                    .quantity(distributionQuantity)
                    .build();

                distributionOrderValueRepository.save(distributionOrderValue);
                distributionOrder.getDistributionOrderValues().add(distributionOrderValue);
            }
        }
    }

    private void updateDistributionKeyValues(final DistributionOrder distributionOrder) {
        for (final var distributionKeyValue : distributionOrder.getDistributionKey().getDistributionKeyValues()) {
            final var percent = distributionKeyValue.getValue();

            final var storeQuantity = (percent != null && percent.compareTo(BigDecimal.ZERO) > 0)
                ? BigDecimal.valueOf(distributionOrder.getQuantity()).multiply(percent.divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP))
                : BigDecimal.ZERO;

            final var existingValue = distributionOrder.getDistributionOrderValues().stream()
                .filter(it -> it.getStoreId().equals(Integer.valueOf(distributionKeyValue.getKey())))
                .findFirst();

            if (existingValue.isPresent()) {
                existingValue.get().setQuantity(getRoundedQuantity(storeQuantity));
                distributionOrderValueRepository.save(existingValue.get());
            } else {
                DistributionOrderValue distributionOrderValue = DistributionOrderValue.builder()
                    .distributionOrder(distributionOrder)
                    .storeId(Integer.valueOf(distributionKeyValue.getKey()))
                    .quantity(getRoundedQuantity(storeQuantity))
                    .build();

                distributionOrderValueRepository.save(distributionOrderValue);
                distributionOrder.getDistributionOrderValues().add(distributionOrderValue);
            }
        }
    }

    private int getRoundedQuantity(final @NotNull BigDecimal storeQuantity) {
        if (storeQuantity.remainder(BigDecimal.ONE).compareTo(new BigDecimal("0.30")) >= 0) {
            // If it's .30 or greater, round up using CEILING mode
            return storeQuantity.setScale(0, RoundingMode.CEILING).intValue();
        } else {
            // If it's less than .30, round down using DOWN mode
            return storeQuantity.setScale(0, RoundingMode.DOWN).intValue();
        }
    }

    public DistributionOrderResponse deleteDistributionOrder(final @Nonnull Long id) throws InputErrorException {

        final var distributionOrder = requireOne(id);

        distributionOrderRepository.delete(distributionOrder);

        return DistributionOrderResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Deleted distribution order")
            .build();
    }

    @Transactional
    public void executeDistributionOrders() {
        log.info("Executing distribution orders");

        final var openOrders = distributionOrderRepository.findAllByStatus(DistributionOrderStatus.OPEN);

        for (final var distributionOrder : openOrders) {
            if (distributionOrder.getOrderDate() != null && distributionOrder.getOrderDate().equals(LocalDate.now())) {
                log.info("Distribution order {} is due for ordering today {}, executing", distributionOrder.getId(), distributionOrder.getOrderDate());
                addDistributionOrderToBasket(distributionOrder);
            } else if (distributionOrder.getRequestedDeliveryDate() != null && (distributionOrder.getRequestedDeliveryDate().equals(getNextDeliveryDate()) || distributionOrder.getRequestedDeliveryDate().isAfter(getNextDeliveryDate()))) {
                log.info("Distribution order {} requested delivery on {}, ordering today", distributionOrder.getId(), distributionOrder.getRequestedDeliveryDate());
                addDistributionOrderToBasket(distributionOrder);
            }
        }
    }

    private void addDistributionOrderToBasket(DistributionOrder distributionOrder) {
        try {
            for (final var distributionOrderValue : distributionOrder.getDistributionOrderValues()) {
                final var storeId = distributionOrderValue.getStoreId();
                var quantity = getQuantity(distributionOrderValue, storeId);
                if (quantity > 0) {
                    log.info("Adding {} of {} to store {} basket", quantity, distributionOrder.getItemNumber(), storeId);
                    addToStoreBasket(storeId, distributionOrder.getItemNumber(), quantity);
                }
            }

            distributionOrder.setStatus(DistributionOrderStatus.CLOSED);
            distributionOrderRepository.save(distributionOrder);

        } catch (InputErrorException e) {
            log.info("Failed to execute distribution order {}", distributionOrder.getId(), e);
            distributionOrder.setStatus(DistributionOrderStatus.FAILED);
            distributionOrderRepository.save(distributionOrder);
        }
    }

    private LocalDate getNextDeliveryDate() {
        return BasketService.getNextOrderTime(LocalDateTime.now()).toLocalDate().plusDays(2);
    }

    private Integer getQuantity(final DistributionOrderValue distributionOrderValue, final Integer storeId) {
        final var distributionOrder = distributionOrderValue.getDistributionOrder();
        var quantity = distributionOrderValue.getQuantity();

        if (distributionOrder.isDeductSellableStock()) {
            final var sellableStock = stockServiceFacade.getItemCountGroupedByStatus(distributionOrder.getItemNumber(), storeId).getItems().get("SELLABLE");
            if (sellableStock != null) {
                quantity = quantity - sellableStock;
            }
            log.info("Deducting sellable stock from store {}, sellable stock was {}, new quantity {}", storeId, sellableStock, quantity);
        }
        return quantity;
    }

    private void addToStoreBasket(final Integer storeId, final String itemNumber, final Integer quantity) throws InputErrorException {
        log.info("Adding {} of {} to store {} basket", quantity, itemNumber, storeId);
        final var basket = basketService.getBasketOverview(storeId);

        final var basketItem = basket.getItems().stream()
            .filter(it -> it.getItemNumber().equals(itemNumber))
            .findFirst();

        var existingQuantity = basketItem.isPresent() ? basketItem.get().getQuantity().getTotal() : 0;

        if (existingQuantity < quantity) {
            basketService.changeQuantity(storeId, itemNumber, quantity - existingQuantity, DISTRIBUTION_ORDER);
        }
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
