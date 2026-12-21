package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.model.stock.Inventory;
import dk.nuuday.smrbo.model.stock.MinimumStockLevel;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.model.ordering.OrderCard;
import dk.nuuday.smrbo.shipping.model.ordering.OrderViewResponse;
import dk.nuuday.smrbo.shipping.model.shipment.store.ItemEnRoute;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemShipmentRepository;
import dk.nuuday.smrbo.shipping.services.BasketService;
import dk.nuuday.smrbo.shipping.services.StoreOrderService;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import dk.nuuday.smrbo.stock.ItemApi;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Description;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping(path = {"/v1/order"})
@RequiredArgsConstructor
@Tag(name = "OrderView")
@Slf4j
public class OrderViewController {

    private final Tracer tracer;
    private final ItemApi itemApi;
    private final BasketService basketService;
    private final StockServiceFacade stockServiceFacade;
    private final StoreOrderItemShipmentRepository storeOrderItemShipmentRepository;
    private final StoreOrderService storeOrderService;

    @GetMapping(path = "{storeId}", produces = "application/json")
    @Description("Order overview list")
    public ResponseEntity<OrderViewResponse> orderCardsView(@Parameter(description = "Store id", example = "7859")
                                                            @PathVariable final Integer storeId,
                                                            @Parameter(description = "Item group id", example = "RA09")
                                                            @RequestParam(required = false) final String itemGroupId,
                                                            @Parameter(description = "full text search for item number or description (name)", example = "iphone 14")
                                                            @RequestParam(required = false) final String searchInput,
                                                            @Parameter(description = "Sort by", example = "description")
                                                            @RequestParam final String sortBy,
                                                            @Parameter(description = "Sort direction", example = "ASC")
                                                            @RequestParam final Sort.Direction sortDirection,
                                                            @Parameter(description = "Page number", example = "0")
                                                            @RequestParam final Integer page,
                                                            @Parameter(description = "Page size", example = "10")
                                                            @RequestParam final Integer pageSize,
                                                            @Parameter(description = "Assortment Status to filter on", example = "ASSORTMENT")
                                                            @RequestParam(required = false) final List<String> statuses)throws InputErrorException {
        log.info(">>> getOrderView for storeId {}", storeId);
        final var items = itemApi.itemAssortmentDetails(page, pageSize, itemGroupId, storeId, searchInput, sortBy, sortDirection.name(), statuses);
        final var orderingList = getOrderCards(storeId, items.getInventoryList());
        log.info("<<< getOrderList for storeId {}", storeId);

        return ResponseEntity.ok(OrderViewResponse.builder()
            .message("success")
            .orderCard(orderingList)
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .pageNumber(items.getPageNumber())
            .pageSize(items.getPageSize())
            .totalNumberOfItems(items.getTotalNumberOfItems())
            .totalNumberOfPages(items.getTotalNumberOfPages())
            .lastPage(items.isLastPage())
            .build());
    }


    private List<OrderCard> getOrderCards(final Integer storeId,
                                          final List<Inventory> items) throws InputErrorException {

        //get what's in today's basket
        final var basket = basketService.getBasketOverview(storeId);

        final var itemNumbers = items.stream().map(item -> item.getItemDetails().getItemNumber()).toList();
        final var minimumStockLevels = stockServiceFacade.getMinimumStockLevels(List.of(storeId), itemNumbers);

        final var itemsEnRoute = storeOrderItemShipmentRepository.findAllItemsEnRoute(List.of(storeId), itemNumbers);

        final var orderingList = new ArrayList<OrderCard>();
        for (var item : items) {
            final var storeItems = item.getStoreItems().get(storeId + "");

            final String itemNumber = item.getItemDetails().getItemNumber();
            final Integer minimumStockLevel = minimumStockLevels.stream()
                .filter(stockLevel -> stockLevel.getItemNumber().equals(itemNumber))
                .map(MinimumStockLevel::getMinimum)
                .findFirst().orElse(0);

            final var enRoute = itemsEnRoute.stream()
                .filter(it -> it.getItemNumber().equals(itemNumber))
                .map(ItemEnRoute::getQuantity)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(0);

            // Call active-orders
            final var activeOrders = storeOrderService.getActiveOrderItems(storeId, itemNumber);
            final int totalQuantity = activeOrders.stream()
                .mapToInt(order -> {
                    Integer quantity = (Integer) order.get("quantity");
                    return quantity != null ? quantity : 0;
                })
                .sum();

            log.info("Calculated total quantity: {} for storeId: {}, itemNumber: {}", totalQuantity, storeId, itemNumber);


            final int size = storeItems != null ? storeItems.values().stream().flatMap(List::stream).toList().size() : 0;
            final var order = OrderCard.builder()
                .itemNumber(itemNumber)
                .inStock(size)
                .description(item.getItemDetails().getDescription())
                .enRoute(enRoute)
                .minimumStockLevel(minimumStockLevel)
                .manualReplenishmentAllowed(item.getItemDetails().isManualReplenishmentAllowed())
                .ordered(totalQuantity)
                .build();

            if (basket != null) {
                final var itemInBasket = basket.getItems().stream()
                    .filter(basketItem -> basketItem.getItemNumber().equals(itemNumber))
                    .findFirst();
                itemInBasket.ifPresent(basketOverviewItem -> order.setBasketQuantity(basketOverviewItem.getQuantity()));
            }

            orderingList.add(order);
        }
        return orderingList;
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
