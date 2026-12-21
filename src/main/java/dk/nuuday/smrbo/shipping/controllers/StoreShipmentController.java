package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.model.receiving.ScannedItemResponse;
import dk.nuuday.smrbo.shipping.model.shipment.store.ItemsPendingShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipment;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentsResponse;
import dk.nuuday.smrbo.shipping.services.ItemsPendingShipmentService;
import dk.nuuday.smrbo.shipping.services.StoreShipmentService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@Slf4j
@Tag(name = "StoreShipment")
@RequestMapping(path = {"/v1/shipment/store"})
@RequiredArgsConstructor
public class StoreShipmentController {
    private final StoreShipmentService shipmentService;
    private final ItemsPendingShipmentService itemsPendingShipmentService;
    private final Tracer tracer;

    @GetMapping(path = "{trackingNumber}", produces = "application/json")
    @Operation(summary = "Get details about a shipment from its tracking number", operationId = "getStoreShipment")
    public ResponseEntity<StoreShipment> getStoreShipment(@Parameter(description = "The packages track&trace number", example = "373501093090440183", required = true)
                                                          @PathVariable(name = "trackingNumber") final String trackingNumber) throws InputErrorException {

        log.info(">>> getStoreShipment");

        final var shipment = shipmentService.getStoreShipment(trackingNumber);

        log.info("<<< getStoreShipment with trackingNumber {}", trackingNumber);

        return ResponseEntity.ok(shipment);
    }

    @PostMapping(path = "{trackingNumber}/complete", produces = "application/json")
    @Operation(summary = "Force complete a shipment where not all items have been received", operationId = "forceCompleteShipment")
    public ResponseEntity<StoreShipmentResponse> forceCompleteShipment(@Parameter(description = "The packages track&trace number", example = "373501093090440183", required = true)
                                                                       @PathVariable(name = "trackingNumber") final String trackingNumber) throws InputErrorException {

        log.info(">>> forceCompleteShipment");

        final var shipment = shipmentService.forceCompleteShipment(trackingNumber);

        log.info("<<< forceCompleteShipment with trackingNumber {}", trackingNumber);

        return ResponseEntity.ok(StoreShipmentResponse.builder()
            .shipment(shipment)
            .message("Shipment completed")
            .result(Result.SUCCESS)
            .trackingId(getTrackingId())
            .build());
    }

    @GetMapping(path = "/shipments", produces = "application/json")
    @Operation(summary = "Get details about shipments for a store", operationId = "getStoreShipmentsByStoreId")
    public ResponseEntity<StoreShipmentsResponse> getStoreShipmentsByStoreId(@Parameter(description = "The store id", example = "7859")
                                                                             @RequestParam(name = "storeId", required = false) final Integer storeId,
                                                                             @Parameter(description = "The sender store id", example = "7858")
                                                                             @RequestParam(name = "fromStoreId", required = false) final Integer fromStoreId) {

        log.info(">>> getStoreShipments with fromStoreId {}, storeId {}", fromStoreId, storeId);

        final var response = shipmentService.getStoreShipments(fromStoreId, storeId);

        log.info("<<< getStoreShipments");

        return ResponseEntity.ok(
            StoreShipmentsResponse.builder()
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .message("Returning shipments")
                .shipments(response)
                .totalShipmentsCount((long) response.size())
                .build()
        );
    }

    @GetMapping(path = "{storeId}/history", produces = "application/json")
    @Operation(summary = "Get details about shipments for a store", operationId = "getStoreShipmentHistoryByStoreId")
    public ResponseEntity<StoreShipmentsResponse> getStoreShipmentHistoryByStoreId(@Parameter(description = "The store id", example = "7859")
                                                                                   @PathVariable(name = "storeId", required = false) final Integer storeId,
                                                                                   @Parameter(description = "Status of shipment", example = "COMPLETED")
                                                                                   @RequestParam(name = "status", required = false) final StoreShipmentStatus status,
                                                                                   @Parameter(description = "From date", example = "2023-01-01")
                                                                                   @RequestParam(name = "fromDate", required = false) final LocalDate fromDate,
                                                                                   @Parameter(description = "To date", example = "2024-01-01")
                                                                                   @RequestParam(name = "toDate", required = false) final LocalDate toDate,
                                                                                   @Parameter(description = "Page number to filter on", example = "0")
                                                                                   @RequestParam("page") @NotNull final Integer page,
                                                                                   @Parameter(description = "Page size to filter on", example = "10")
                                                                                   @RequestParam("size") @Min(1) @Max(100) final Integer size) {

        log.info(">>> getStoreShipmentHistoryByStoreId with storeId {}, status, {}, fromDate {}, toDate {}, page {}, size {}", storeId, status, fromDate, toDate, page, size);

        final var response = shipmentService.getStoreShipmentsHistory(getTrackingId(), storeId, status, fromDate, toDate, page, size);

        log.debug("<<< getStoreShipmentHistoryByStoreId with storeId {}", storeId);

        return ResponseEntity.ok(response);
    }

    @PutMapping(path = "{trackingNumber}/item/{identifier}", produces = "application/json")
    @Operation(summary = "Scan one of the items from the shipment", operationId = "scanItem")
    public ResponseEntity<ScannedItemResponse> scanItem(@Parameter(description = "The packages track&trace number", example = "373501093090440183", required = true)
                                                        @PathVariable(name = "trackingNumber") final String trackingNumber,
                                                        @Parameter(description = "The items identifier, that is serial number, IMEI or EAN number", example = "194252707203", required = true)
                                                        @PathVariable(name = "identifier") final String identifier) throws InputErrorException {

        log.info(">>> scanItem for package {} with identifier {}", trackingNumber, identifier);

        final var response = shipmentService.scanItem(trackingNumber, identifier);

        response.setTrackingId(getTrackingId());

        log.info("<<< scanItem result {}, item: {}", response.getResult(), response.getItem());
        return ResponseEntity.ok(response);
    }

    @PutMapping(path = "{trackingNumber}/item/{ean}/quantity/{quantity}", produces = "application/json")
    @Operation(summary = "Confirm the quantity of a specific identifier", operationId = "confirmQuantity")
    public ResponseEntity<ScannedItemResponse> confirmQuantity(@Parameter(description = "The packages track&trace number", example = "373501093090440183", required = true)
                                                               @PathVariable(name = "trackingNumber") final String trackingNumber,
                                                               @Parameter(description = "The items identifier, must be EAN number of non serialized item", example = "194252707203", required = true)
                                                               @PathVariable(name = "ean") final String ean,
                                                               @Parameter(description = "The confirmed quantity of this item", example = "2", required = true)
                                                               @PathVariable(name = "quantity") final Integer quantity) throws InputErrorException, InternalErrorException {

        log.info(">>> confirmQuantity for package {} with ean {} and quantity {}", trackingNumber, ean, quantity);

        final var response = shipmentService.confirmQuantity(trackingNumber, ean, quantity);

        response.setTrackingId(getTrackingId());

        log.info("<<< confirmQuantity result {}, item: {}", response.getResult(), response.getItem());
        return ResponseEntity.ok(response);
    }

    @PutMapping(path = "{trackingNumber}/item/{ean}/unexpected", produces = "application/json")
    @Operation(summary = "Add an unexpected item", operationId = "addUnexpectedItem")
    public ResponseEntity<ScannedItemResponse> addUnexpectedItem(@Parameter(description = "The packages track&trace number", example = "373501093090440183", required = true)
                                                                 @PathVariable(name = "trackingNumber") final String trackingNumber,
                                                                 @Parameter(description = "The items EAN number", example = "194252707203", required = true)
                                                                 @PathVariable(name = "ean") final String ean,
                                                                 @Parameter(description = "IMEI/Serial number for serialized items", example = "357590497672740")
                                                                 @RequestParam(name = "serialno", required = false) final String serialno) throws InputErrorException, InternalErrorException {

        log.info(">>> addUnexpectedItem for package {} with ean {} and serialno {}", trackingNumber, ean, serialno);

        final var response = shipmentService.addUnexpectedItem(trackingNumber, ean, serialno);

        response.setTrackingId(getTrackingId());

        log.info("<<< addUnexpectedItem result {}, item: {}", response.getResult(), response.getItem());
        return ResponseEntity.ok(response);
    }

    @GetMapping(path = "{storeId}/pending-items", produces = "application/json")
    @Operation(summary = "Get list of items pending shipment from the store", operationId = "getItemsPendingShipment")
    public ResponseEntity<ItemsPendingShipmentResponse> getItemsPendingShipment(@Parameter(description = "The store id", example = "7859")
                                                                                @PathVariable(name = "storeId", required = false) final Integer storeId,
                                                                                @Parameter(description = "Page number to filter on", example = "0")
                                                                                @RequestParam("page") @NotNull final Integer page,
                                                                                @Parameter(description = "Page size to filter on", example = "10")
                                                                                @RequestParam("size") @Min(1) @Max(100) final Integer size) {

        log.info(">>> getItemsPendingShipment with storeId {}, page {}, size {}", storeId, page, size);

        final var items = itemsPendingShipmentService.getItemsPendingShipment(storeId, null, page, size);

        log.debug("<<< getItemsPendingShipment with storeId {}", storeId);

        return ResponseEntity.ok(ItemsPendingShipmentResponse.builder()
            .message("Returning items pending shipment")
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .items(items)
            .build());
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
