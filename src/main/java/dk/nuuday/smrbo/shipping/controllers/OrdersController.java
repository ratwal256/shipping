package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.model.ordering.Order;
import dk.nuuday.smrbo.shipping.model.ordering.OrderHistoryResponse;
import dk.nuuday.smrbo.shipping.model.ordering.OrderItemPendingShipment;
import dk.nuuday.smrbo.shipping.services.StoreOrderService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(path = {"/v1/orders"})
@RequiredArgsConstructor
@Tag(name = "Orders")
@Slf4j
public class OrdersController {

    private final Tracer tracer;
    private final StoreOrderService storeOrderService;

    @GetMapping(produces = "application/json")
    @Operation(summary = "Get order history", operationId = "getOrderHistory")
    public ResponseEntity<OrderHistoryResponse> getOrderHistory(@Parameter(description = "The store id", example = "7859")
                                                                @RequestParam(name = "storeId", required = false) final Integer storeId,
                                                                @Parameter(description = "Optional from date", example = "2023-01-01")
                                                                @RequestParam(name = "fromDate", required = false) final LocalDate fromDate,
                                                                @Parameter(description = "Optional to date", example = "2024-01-01")
                                                                @RequestParam(name = "toDate", required = false) final LocalDate toDate,
                                                                @Parameter(description = "Order id or item number/description", example = "11600000")
                                                                @RequestParam(required = false) final String searchInput,
                                                                @Parameter(description = "Page number to filter on", example = "0")
                                                                @RequestParam("page") @NotNull final Integer page,
                                                                @Parameter(description = "Page size to filter on", example = "10")
                                                                @RequestParam("size") @Min(1) @Max(100) final Integer size,
                                                                @Parameter(description = "Sort direction", example = "ASC")
                                                                @RequestParam(required = false, defaultValue = "ASC") final Sort.Direction sortDirection) {

        final var storeOrders = storeOrderService.getOrderHistory(storeId, fromDate, toDate, searchInput, page, size, sortDirection);

        final var orders = new ArrayList<Order>();

        for (var storeOrder : storeOrders.getContent()) {
            orders.add(storeOrderService.buildOrder(storeOrder, false));
        }

        return ResponseEntity.ok(OrderHistoryResponse.builder()
            .message("Returning order history")
            .orders(orders)
            .pageNumber(storeOrders.getNumber())
            .totalNumberOfItems(storeOrders.getTotalElements())
            .totalNumberOfPages(storeOrders.getTotalPages())
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .build());
    }

    @GetMapping(path = "{orderId}", produces = "application/json")
    @Operation(summary = "Get order summary", operationId = "getOrderSummary")
    public ResponseEntity<Order> getOrderSummary(@Parameter(description = "The order id", example = "5d44c7b9-9e78-4ef5-a376-25ffc70d78e3")
                                                 @PathVariable(name = "orderId") final String orderId) {

        final var order = storeOrderService.getOrder(orderId);

        return order.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping(path = "{storeId}/pending-shipment", produces = "application/json")
    @Operation(summary = "Get list of items that have been ordered but not sent", operationId = "getOrderItemsPendingShipment")
    public ResponseEntity<List<OrderItemPendingShipment>> getOrderItemsPendingShipment(@Parameter(description = "The store id", example = "7859")
                                                                                       @PathVariable(name = "storeId") final Integer storeId) {

        final var orderItems = storeOrderService.getOrderItemsPendingShipment(storeId);
        log.info("Returning {} order items pending shipment", orderItems.size());
        return ResponseEntity.ok(orderItems);
    }

    @GetMapping(path = "{storeId}/{itemNumber}", produces = "application/json")
    @Operation(summary = "Get active orders for item in store", operationId = "getActiveOrders")
    public ResponseEntity<List<Map<String, Object>>> getActiveOrders(
        @Parameter(description = "The store ID", example = "7859")
        @PathVariable("storeId") final Integer storeId,

        @Parameter(description = "The item number", example = "11600000")
        @PathVariable("itemNumber") final String itemNumber) {

        log.info("Fetching active orders for storeId: {}, itemNumber: {}", storeId, itemNumber);

        List<Map<String, Object>> activeOrders = storeOrderService.getActiveOrderItems(storeId, itemNumber);
        log.info("Returning {} active orders for storeId: {}, itemNumber: {}", activeOrders.size(), storeId, itemNumber);

        return ResponseEntity.ok(activeOrders);
    }

    @PostMapping(path = "retryRejectedStoreOrder", produces = "application/json")
    @Operation(summary = "Retry the Rejected order for items in store order", operationId = "retryRejectedStoreOrder")
    public void retryRejectedStoreOrder(@Parameter(description = "The storeOrder reference of item ")
                                          @RequestBody @Valid final List<String> storeOrderReferences) throws InputErrorException {

        log.info(">>> retryRejectedStoreOrder {}",storeOrderReferences);

        storeOrderService.retryStoreOrder(storeOrderReferences);

        log.info("<<< retryRejectedStoreOrder SUCCESS");


    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
