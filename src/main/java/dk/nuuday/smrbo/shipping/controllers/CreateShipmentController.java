package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.model.stock.ReturnItemsRequest;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.model.shipment.create.AddToCreateShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.create.ChangeStatusCreateShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.create.Courier;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentType;
import dk.nuuday.smrbo.shipping.model.shipment.create.NonSpecificItem;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import dk.nuuday.smrbo.shipping.services.CreateShipmentService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@Slf4j
@Tag(name = "CreateShipment")
@RequestMapping(path = {"/v1/shipment/create"})
@RequiredArgsConstructor
@Valid
public class CreateShipmentController {

    private final CreateShipmentService createShipmentService;
    private final Tracer tracer;


    @GetMapping(path = "{storeId}", produces = "application/json")
    @Operation(summary = "Get details about the current shipment being created", operationId = "getCurrentStoreShipment")
    public ResponseEntity<CreateShipmentResponse> getCurrentStoreShipment(@Parameter(description = "The store id", example = "7878", required = true)
                                                                          @PathVariable(name = "storeId") @NotNull final Integer storeId,
                                                                          @Parameter(description = "Item group id to filter on")
                                                                          @RequestParam(name = "itemGroupId", required = false) final String itemGroupId,
                                                                          @Parameter(description = "Return reason to filter on")
                                                                          @RequestParam(name = "reason", required = false) final ReturnItemsRequest.ReturnReasonEnum reason,
                                                                          @Parameter(description = "Which type of shipment to create", example = "SPECIFIC_ITEMS")
                                                                          @RequestParam(name = "type", required = false) final CreateShipmentType type) throws InputErrorException {

        log.info("Getting current shipment for store: {}", storeId);

        final var shipmentDetails = createShipmentService.getCurrentStoreShipment(storeId, itemGroupId, reason, type != null ? type : CreateShipmentType.SPECIFIC_ITEMS);

        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Success")
            .trackingId(getTrackingId())
            .build());
    }

    @PutMapping(path = "{storeId}/{identifier}", produces = "application/json")
    @Operation(summary = "Add items to shipment", operationId = "addItemToShipment")
    public ResponseEntity<AddToCreateShipmentResponse> addItemToShipment(@Parameter(description = "The store id", example = "7878", required = true)
                                                                         @PathVariable(name = "storeId") @NotNull final Integer storeId,
                                                                         @Parameter(description = "The items identifier, e.g EAN or IMEI", example = "3324324242", required = true)
                                                                         @PathVariable(name = "identifier") @NotEmpty final String identifier) throws InputErrorException {

        log.info("Adding item identifier {} to shipment for store: {}", identifier, storeId);

        final var response = createShipmentService.addItemToShipment(storeId, identifier);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping(path = "{storeId}", produces = "application/json")
    @Operation(summary = "Remove item from shipment", operationId = "removeItemFromShipment")
    public ResponseEntity<CreateShipmentResponse> removeItemFromShipment(@Parameter(description = "The store id", example = "7878", required = true)
                                                                         @PathVariable(name = "storeId") final Integer storeId,
                                                                         @Parameter(description = "The items id", example = "1", required = true)
                                                                         @RequestParam(name = "id") final Long id) throws InputErrorException {

        log.info("Removing item id {} from shipment for store: {}", id, storeId);

        final var shipmentDetails = createShipmentService.removeItemFromShipment(storeId, id);

        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Item removed from shipment")
            .trackingId(getTrackingId())
            .build());
    }

    @PostMapping(path = "{storeId}/non-specific-item", produces = "application/json")
    @Operation(summary = "Add items to shipment", operationId = "addNonSpecificItemToShipment")
    public ResponseEntity<CreateShipmentResponse> addNonSpecificItemToShipment(@Parameter(description = "The store id", example = "7878", required = true)
                                                                               @PathVariable(name = "storeId") @NotNull final Integer storeId,
                                                                               @Parameter(description = "Details about the item", required = true)
                                                                               @RequestBody @Valid final NonSpecificItem item) throws InputErrorException {

        log.info("Adding non specific item {} to shipment for store: {}", item, storeId);

        final var response = createShipmentService.addNonSpecificItemToShipment(storeId, item);

        return ResponseEntity.ok(response);
    }

    @PutMapping(path = "{storeId}/non-specific-item/{id}", produces = "application/json")
    @Operation(summary = "Update quantity of non specific item in shipment", operationId = "updateNonSpecificItemInShipment")
    public ResponseEntity<CreateShipmentResponse> updateNonSpecificItemInShipment(@Parameter(description = "The store id", example = "7878", required = true)
                                                                                  @PathVariable(name = "storeId") @NotNull final Integer storeId,
                                                                                  @Parameter(description = "The items id", example = "1", required = true)
                                                                                  @PathVariable(name = "id") @NotNull final Long id,
                                                                                  @Parameter(description = "New quantity, 0 to remove", required = true)
                                                                                  @RequestParam("quantity") @NotNull final Integer quantity) throws InputErrorException {

        log.info("Updating non specific item id {} to quantity {} in shipment for store: {}", id, quantity, storeId);

        final var response = createShipmentService.updateNonSpecificItemInShipment(storeId, id, quantity);

        return ResponseEntity.ok(response);
    }

    @PutMapping(path = "{storeId}/recipient", produces = "application/json")
    @Operation(summary = "Set recipient on the shipment", operationId = "setRecipientOnShipment")
    public ResponseEntity<CreateShipmentResponse> setRecipientOnShipment(@Parameter(description = "The store id", example = "7878", required = true)
                                                                         @PathVariable(name = "storeId") final Integer storeId,
                                                                         @Parameter(description = "The store id in case of recipient being a store", example = "7859")
                                                                         @RequestParam(name = "recipientStoreId", required = false) final Integer recipientStoreId,
                                                                         @Parameter(description = "The location id in case of recipient not being a store", example = "1")
                                                                         @RequestParam(name = "recipientLocationId", required = false) final Long recipientLocationId) throws InputErrorException {

        log.info("Setting recipient on shipment for store: {} to store/location {}/{}", storeId, recipientStoreId, recipientLocationId);

        final var shipmentDetails = createShipmentService.setRecipientOnShipment(storeId, recipientStoreId, recipientLocationId);

        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Recipient set on shipment")
            .trackingId(getTrackingId())
            .build());
    }

    @PutMapping(path = "{storeId}/pickup-time/{pickupTime}", produces = "application/json")
    @Operation(summary = "Set the earliest pickup time", operationId = "setEarliestPickupTime")
    public ResponseEntity<CreateShipmentResponse> setEarliestPickupTime(@Parameter(description = "The store id", example = "7878", required = true)
                                                                        @PathVariable(name = "storeId") final Integer storeId,
                                                                        @Parameter(description = "The earliest pickup time", example = "2024-02-04 14:00")
                                                                        @PathVariable(name = "pickupTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm") final LocalDateTime pickupTime) throws InputErrorException {

        log.info("Setting earliest pickup time on shipment for store: {} to {}", storeId, pickupTime);

        final var shipmentDetails = createShipmentService.setEarliestPickupTime(storeId, pickupTime);

        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Pickup time set on shipment")
            .trackingId(getTrackingId())
            .build());
    }

    @DeleteMapping(path = "{storeId}/pickup-time", produces = "application/json")
    @Operation(summary = "Remove requested pickup time", operationId = "unsetEarliestPickupTime")
    public ResponseEntity<CreateShipmentResponse> unsetEarliestPickupTime(@Parameter(description = "The store id", example = "7878", required = true)
                                                                          @PathVariable(name = "storeId") final Integer storeId) throws InputErrorException {

        log.info("Unsetting earliest pickup time on shipment for store: {}", storeId);

        final var shipmentDetails = createShipmentService.setEarliestPickupTime(storeId, null);

        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Pickup time unset on shipment")
            .trackingId(getTrackingId())
            .build());
    }

    @PutMapping(path = "{storeId}/weight/{weight}", produces = "application/json")
    @Operation(summary = "Set the package weight in grams", operationId = "setPackageWeight")
    public ResponseEntity<CreateShipmentResponse> setPackageWeight(@Parameter(description = "The store id", example = "7878", required = true)
                                                                   @PathVariable(name = "storeId") final Integer storeId,
                                                                   @Parameter(description = "The packages weight in grams", example = "500")
                                                                   @PathVariable(name = "weight") final Integer weight) throws InputErrorException {

        log.info("Setting package weight on shipment for store: {} to {}", storeId, weight);

        final var shipmentDetails = createShipmentService.setPackageWeight(storeId, weight);

        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Weight set on shipment")
            .trackingId(getTrackingId())
            .build());
    }

    @PutMapping(path = "{storeId}/courier/{courier}", produces = "application/json")
    @Operation(summary = "Set how shipment will be delivered, POSTNORD or MANUAL", operationId = "setCourier")
    public ResponseEntity<CreateShipmentResponse> setCourier(@Parameter(description = "The store id", example = "7878", required = true)
                                                             @PathVariable(name = "storeId") final Integer storeId,
                                                             @Parameter(description = "The courier handling the shipment", example = "POSTNORD")
                                                             @PathVariable(name = "courier") final Courier courier,
                                                             @Parameter(description = "Name of person handling manual shipment")
                                                             @RequestParam(name = "handledBy", required = false) final String handledBy) throws InputErrorException {

        log.info("Setting courier on shipment for store: {} to {} (handled by {})", storeId, courier, handledBy);

        final var shipmentDetails = createShipmentService.setCourier(storeId, courier, handledBy);

        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Courier set on shipment")
            .trackingId(getTrackingId())
            .build());
    }

    @PostMapping(path = "{storeId}", produces = "application/json")
    @Operation(summary = "Create the shipment, generating tracking number etc", operationId = "createStoreShipment")
    public ResponseEntity<CreateShipmentResponse> createStoreShipment(@Parameter(description = "The store id", example = "7878", required = true)
                                                                      @PathVariable(name = "storeId") @NotNull final Integer storeId) throws InputErrorException, InternalErrorException {

        log.info("Creating shipment for storeId: {}", storeId);

        final var shipmentDetails = createShipmentService.createStoreShipment(storeId);

        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Shipment created with trackingNumber " + shipmentDetails.getTrackingNumber())
            .trackingId(getTrackingId())
            .build());
    }

    @PostMapping(path = "{storeId}/label", produces = "application/pdf")
    @Operation(summary = "Get the generated shipment label after the call to createShipment", operationId = "getShipmentLabel")
    public ResponseEntity<byte[]> getShipmentLabel(@Parameter(description = "The store id", example = "7878", required = true)
                                                   @PathVariable(name = "storeId") @NotNull final Integer storeId,
                                                   @Parameter(description = "The shipments tracking number", example = "35352532522", required = true)
                                                   @RequestParam(name = "trackingNumber") final String trackingNumber) {

        log.info("Get shipment label for storeId: {}, trackingNumber {}", storeId, trackingNumber);

        return createShipmentService.getShipmentLabel(storeId, trackingNumber);
    }

    @PutMapping(path = "{storeId}/status/{status}", produces = "application/json")
    @Operation(summary = "Set the package weight in grams", operationId = "setShipmentStatus")
    public ResponseEntity<ChangeStatusCreateShipmentResponse> setShipmentStatus(@Parameter(description = "The store id", example = "7878", required = true)
                                                                                @PathVariable(name = "storeId") final Integer storeId,
                                                                                @Parameter(description = "Status of the shipment", example = "WAITING_FOR_PICKUP", required = true)
                                                                                @PathVariable(name = "status") final StoreShipmentStatus status,
                                                                                @Parameter(description = "The shipments tracking number", example = "35352532522", required = true)
                                                                                @RequestParam(name = "trackingNumber") final String trackingNumber) {

        log.info("Setting shipment status on shipment for store: {} to {} with trackingNumber {}", storeId, status, trackingNumber);

        createShipmentService.setShipmentStatus(storeId, status, trackingNumber);

        return ResponseEntity.ok(ChangeStatusCreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .message("Status set on shipment")
            .trackingId(getTrackingId())
            .build());
    }

    @GetMapping(path = "tracking/{trackingNumber}", produces = "application/json")
    @Operation(summary = "Get shipment details by tracking number", operationId = "getShipmentByTrackingNumber")
    public ResponseEntity<CreateShipmentResponse> getShipmentByTrackingNumber(
        @Parameter(description = "The shipment's tracking number", example = "00370733745004308947", required = true)
        @PathVariable(name = "trackingNumber") @NotEmpty final String trackingNumber) {

        log.info("Fetching shipment with tracking number: {}", trackingNumber);

        final var shipmentDetails = createShipmentService.getShipmentByTrackingNumber(trackingNumber);

        if (shipmentDetails == null) {
            return ResponseEntity.ok(CreateShipmentResponse.builder()
                    .result(Result.INTERNAL_ERROR)
                .message("Shipment not found for tracking number: " + trackingNumber)
                .trackingId(getTrackingId())
                .build());
        }
        return ResponseEntity.ok(CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Shipment found")
            .trackingId(getTrackingId())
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
