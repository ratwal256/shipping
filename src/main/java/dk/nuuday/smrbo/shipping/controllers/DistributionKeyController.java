package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.ErrorResponse;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyCreateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyCreateResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyListResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyRemoveResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyType;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyUpdateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyUpdateResponse;
import dk.nuuday.smrbo.shipping.services.DistributionKeyService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@Tag(name = "DistributionKey")
@RequestMapping(path = {"/v1/distribution-key"})
@RequiredArgsConstructor

public class DistributionKeyController {
    private final DistributionKeyService distributionKeyService;
    private final Tracer tracer;

    @PostMapping(produces = "application/json")
    @Operation(summary = "Create distribution key", operationId = "createDistributionKey")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionKeyCreateResponse.class)))
    public ResponseEntity<DistributionKeyCreateResponse> createDistributionKey(@Parameter(description = "Create distribution key.", required = true)
                                                                               @Valid @RequestBody DistributionKeyCreateRequest request) throws InputErrorException {
        log.info(">>> createDistributionKey, request {}", request);
        var distributionKey = distributionKeyService.createDistributionKey(request, getTrackingId());
        log.info("<<< createDistributionKey");
        return ResponseEntity.ok(distributionKey);
    }

    @DeleteMapping(path = "/{id}", produces = "application/json")
    @Operation(summary = "Remove distribution key.", operationId = "deleteDistributionKey")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionKeyRemoveResponse.class)))
    public ResponseEntity<DistributionKeyRemoveResponse> deleteDistributionKey(@Parameter(description = "Distribution key id.", required = true)
                                                                               @PathVariable(name = "id") final Long id) throws InputErrorException {

        log.info(">>> deleteDistributionKey id {} ", id);
        final var response = distributionKeyService.deleteDistributionKey(id, getTrackingId());
        log.info("<<< deleteDistributionKey");
        return ResponseEntity.ok(response);
    }

    @GetMapping(produces = "application/json")
    @Operation(summary = "List distribution keys.", operationId = "listDistributionKeys")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionKeyListResponse.class)))
    public ResponseEntity<DistributionKeyListResponse> listDistributionKeys(@Parameter(description = "Distribution key name.", example = "iPhone Pro fordeling")
                                                                            @RequestParam(required = false) final String distributionKeyName,
                                                                            @Parameter(description = "Distribution key type.", example = "WEEK")
                                                                            @RequestParam(required = false) final DistributionKeyType keyType,
                                                                            @Parameter(description = "page number to filter on", example = "0")
                                                                            @RequestParam @NotNull final Integer page,
                                                                            @Parameter(description = "page size to filter on", example = "10")
                                                                            @RequestParam @Min(1) @Max(100) final Integer size) {

        log.info(">>> listDistributionKeys, distributionKeyName {} keyType {}", distributionKeyName, keyType);
        var response = distributionKeyService.listDistributionKeys(distributionKeyName, keyType, page, size, getTrackingId());
        log.info("<<< listDistributionKeys");
        return ResponseEntity.ok(response);
    }

    @GetMapping(path = "/{id}", produces = "application/json")
    @Operation(summary = "Distribution keys by Id.", operationId = "getDistributionKey")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionKeyListResponse.class)))
    public ResponseEntity<DistributionKeyListResponse> getDistributionKey(@Parameter(description = "Distribution key id.", required = true)
                                                                          @PathVariable(name = "id") final Long id) throws InputErrorException {
        log.info(">>> listDistributionKeysById, id {} ", id);
        var response = distributionKeyService.getDistributionKey(id, getTrackingId());
        log.info("<<< listDistributionKeysById");
        return ResponseEntity.ok(response);
    }

    @PutMapping(path = "/{id}", produces = "application/json")
    @Operation(summary = "Update distribution keys.", operationId = "updateDistributionKey")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = DistributionKeyListResponse.class)))
    public ResponseEntity<DistributionKeyUpdateResponse> updateDistributionKey(@Parameter(description = "Distribution key id.", required = true)
                                                                               @PathVariable(name = "id") final Long id,
                                                                               @Valid @RequestBody final DistributionKeyUpdateRequest request) throws InputErrorException {

        log.info(">>> updateDistributionKey, id {} request {}", id, request);
        var response = distributionKeyService.updateDistributionKey(id, request, getTrackingId());
        log.info("<<< updateDistributionKey");
        return ResponseEntity.ok(response);
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}

