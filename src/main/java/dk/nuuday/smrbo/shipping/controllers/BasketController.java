package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.model.basket.BasketOverview;
import dk.nuuday.smrbo.shipping.model.basket.BasketResponse;
import dk.nuuday.smrbo.shipping.model.basket.BulkUpdateBasket;
import dk.nuuday.smrbo.shipping.services.BasketService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static dk.nuuday.smrbo.shipping.model.basket.BasketItemType.MANUAL_ORDER;

@RestController
@Slf4j
@Tag(name = "Basket")
@RequestMapping(path = {"/v1/basket"})
@RequiredArgsConstructor
@Validated
public class BasketController {
    private final BasketService basketService;
    private final Tracer tracer;

    @GetMapping(path = "{storeId}", produces = "application/json")
    @Operation(summary = "Get current basket for store", operationId = "getCurrentBasket")
    public BasketResponse getCurrentBasket(@Parameter(description = "The store id to get basket for", example = "7859", required = true)
                                           @PathVariable(name = "storeId") final Integer storeId) throws InputErrorException {

        final var basket = basketService.getBasketOverview(storeId);

        return getSuccessResponse(basket, "Returning current basket");
    }

    @PutMapping(path = "{storeId}/{itemNumber}", produces = "application/json")
    @Operation(summary = "Change quantity for basket item", operationId = "changeQuantity")
    public BasketResponse changeQuantity(@Parameter(description = "The store id to work on", example = "7859", required = true)
                                         @PathVariable(name = "storeId") @NotNull final Integer storeId,
                                         @Parameter(description = "The itemNumber to change quantity for", example = "600631", required = true)
                                         @PathVariable(name = "itemNumber") @NotEmpty final String itemNumber,
                                         @Parameter(description = "New quantity", required = true, example = "1")
                                         @RequestParam(name = "quantity") @NotNull final Integer quantity) throws InputErrorException {

        final var basket = basketService.changeQuantity(storeId, itemNumber, quantity, MANUAL_ORDER);

        return getSuccessResponse(basket);
    }

    @PutMapping(path = "{storeId}", produces = "application/json")
    @Operation(summary = "Change quantity for basket item", operationId = "bulkAddAutomaticReplenishment")
    public BasketResponse bulkAddAutomaticReplenishment(@Parameter(description = "The store id to work on", example = "7859", required = true)
                                                        @PathVariable(name = "storeId") @NotNull final Integer storeId,
                                                        @Parameter(description = "Map of itemNumbers and quantity to add", required = true)
                                                        @RequestBody final BulkUpdateBasket request) throws InputErrorException {

        final var basket = basketService.bulkAddAutomaticReplenishment(storeId, request);

        return getSuccessResponse(basket);
    }

    private BasketResponse getSuccessResponse(final BasketOverview basket) {
        return getSuccessResponse(basket, null);
    }

    private BasketResponse getSuccessResponse(final BasketOverview basket, final String message) {
        return BasketResponse.builder()
            .result(Result.SUCCESS)
            .message(message == null ? "Basked updated" : message)
            .basket(basket)
            .trackingId(getTrackingId())
            .build();
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
