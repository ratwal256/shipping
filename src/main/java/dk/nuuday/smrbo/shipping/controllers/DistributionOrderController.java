package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.ErrorResponse;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderCreateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderListResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderUpdateRequest;
import dk.nuuday.smrbo.shipping.services.DistributionOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@Slf4j
@Tag(name = "DistributionOrder")
@RequestMapping(path = {"/v1/distribution-order"})
@RequiredArgsConstructor
@Validated
public class DistributionOrderController {
    private final DistributionOrderService distributionOrderService;

    @GetMapping(produces = "application/json")
    @Operation(summary = "List distribution order.", operationId = "listDistributionOrders")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionOrderListResponse.class)))
    public ResponseEntity<DistributionOrderListResponse> listDistributionOrders(@Parameter(description = "Search input: orderId, item name, itemNumber", example = "1000")
                                                                                @RequestParam(required = false) final String searchInput,
                                                                                @Parameter(description = "Optional item group id", example = "AJ24")
                                                                                @RequestParam(required = false) final String itemGroupId,
                                                                                @Parameter(description = "Optional from date", example = "2023-01-01")
                                                                                @RequestParam(name = "fromDate", required = false) final LocalDate fromDate,
                                                                                @Parameter(description = "Optional to date", example = "2024-01-01")
                                                                                @RequestParam(name = "toDate", required = false) final LocalDate toDate,
                                                                                @Parameter(description = "Page number to filter on", example = "0")
                                                                                @RequestParam("page") @NotNull final Integer page,
                                                                                @Parameter(description = "Page size to filter on", example = "10")
                                                                                @RequestParam("size") @Min(1) @Max(100) final Integer size

    ) {

        log.info(">>> listDistributionOrders: searchInput={}, itemGroupId={}, fromDate={}, toDate={}, page={}, size={}", searchInput, itemGroupId, fromDate, toDate, page, size);
        var response = distributionOrderService.listDistributionOrders(searchInput, itemGroupId, fromDate, toDate, page, size);
        log.info("<<< listDistributionOrders");
        return ResponseEntity.ok(response);
    }

    @PostMapping(produces = "application/json")
    @Operation(summary = "Create a new distribution order.", operationId = "createDistributionOrder")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionOrderResponse.class)))
    public ResponseEntity<DistributionOrderResponse> createDistributionOrder(@Parameter(description = "Details to create a new distribution order", required = true)
                                                                             @RequestBody @Valid final DistributionOrderCreateRequest createRequest) throws InputErrorException {

        log.info(">>> createDistributionOrder: {}", createRequest);
        var response = distributionOrderService.createDistributionOrder(createRequest);
        log.info("<<< createDistributionOrder");
        return ResponseEntity.ok(response);
    }

    @GetMapping(path = "{id}", produces = "application/json")
    @Operation(summary = "Update a distribution order.", operationId = "getDistributionOrder")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionOrderResponse.class)))
    public ResponseEntity<DistributionOrderResponse> getDistributionOrder(@Parameter(description = "Id of the distribution order", required = true)
                                                                          @PathVariable final Long id) throws InputErrorException {

        log.info(">>> getDistributionOrder: {}", id);
        var response = distributionOrderService.getDistributionOrder(id);
        log.info("<<< getDistributionOrder");
        return ResponseEntity.ok(response);
    }

    @PutMapping(path = "{id}", produces = "application/json")
    @Operation(summary = "Update a distribution order.", operationId = "updateDistributionOrder")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionOrderResponse.class)))
    public ResponseEntity<DistributionOrderResponse> updateDistributionOrder(@Parameter(description = "Id of the distribution order", required = true)
                                                                             @PathVariable final Long id,
                                                                             @Parameter(description = "Details to update on the distribution order", required = true)
                                                                             @RequestBody @Valid final DistributionOrderUpdateRequest updateRequest) throws InputErrorException {

        log.info(">>> updateDistributionOrder: {}", updateRequest);
        var response = distributionOrderService.updateDistributionOrder(id, updateRequest);
        log.info("<<< updateDistributionOrder");
        return ResponseEntity.ok(response);
    }

    @DeleteMapping(path = "{id}", produces = "application/json")
    @Operation(summary = "Delete a new distribution order.", operationId = "deleteDistributionOrder")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionOrderResponse.class)))
    public ResponseEntity<DistributionOrderResponse> deleteDistributionOrder(@Parameter(description = "Id of the distribution order", required = true)
                                                                             @PathVariable final Long id) throws InputErrorException {

        log.info(">>> deleteDistributionOrder: {}", id);
        var response = distributionOrderService.deleteDistributionOrder(id);
        log.info("<<< deleteDistributionOrder");
        return ResponseEntity.ok(response);
    }

}

