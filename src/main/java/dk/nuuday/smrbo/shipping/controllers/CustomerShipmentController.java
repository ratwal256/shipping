package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentRequest;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentsResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.RetryCustomerOrderRequest;
import dk.nuuday.smrbo.shipping.services.CustomerShipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@Slf4j
@Tag(name = "CustomerShipment")
@RequestMapping(path = {"/v1/shipment/customer"})
@RequiredArgsConstructor
public class CustomerShipmentController {
    private final CustomerShipmentService customerShipmentService;

    @PostMapping(produces = "application/json")
    @Operation(summary = "Create a customer shipment request", operationId = "createCustomerShipment")
    public CustomerShipmentResponse createCustomerShipment(@Parameter(description = "Details about the requested shipment", required = true)
                                                           @RequestBody @Valid final CustomerShipmentRequest request) throws InputErrorException {

        log.info(">>> createCustomerShipment : {}", request);

        final var response = customerShipmentService.createCustomerShipment(request);

        log.info("<<< createCustomerShipment: {}", response);

        return response;
    }

    @PostMapping(path = "/retryCustomerShipments" ,produces = "application/json")
    @Operation(summary = "retryCustomerShipments API ", operationId = "retryCustomerShipments")
    public CustomerShipmentResponse retryCustomerShipments (@Parameter(description = "The Shipment References of item ")
                                                                 @RequestBody @Valid final RetryCustomerOrderRequest request) throws InputErrorException {

        log.info(">>> RetryCustomerOrderRequest {}", request);

        final var response = customerShipmentService.retryCustomerShipments(request);

        log.info("<<< RetryCustomerOrderRequest");

        return response;
    }

    @PostMapping(path = "/retryShipmentCallback" ,produces = "application/json")
    @Operation(summary = "retryShipmentCallback API ", operationId = "retryShipmentCallback")
    public void retryShipmentCallback (@Parameter(description = "The Shipment References of item ")
                                                             @RequestBody @Valid final List<String> ShipmentRefrencesList) throws InputErrorException {

        log.info(">>> retryShipmentCallback {}", ShipmentRefrencesList);

        customerShipmentService.retryShipmentCallback(ShipmentRefrencesList);

        log.info("<<< retryShipmentCallback");

    }

    @DeleteMapping(produces = "application/json")
    @Operation(summary = "Cancel a customer shipment request again", operationId = "cancelCustomerShipment")
    public CustomerShipmentResponse cancelCustomerShipment(@Parameter(description = "Shipment tracking id used used when creating request", required = true)
                                                           @RequestParam @NotEmpty final String shipmentTrackingId) throws InputErrorException {

        log.info(">>> cancelCustomerShipment {}", shipmentTrackingId);

        final var response = customerShipmentService.cancelCustomerShipment(shipmentTrackingId);

        log.info("<<< cancelCustomerShipment");

        return response;
    }


    @GetMapping(produces = "application/json")
    @Operation(summary = "Get store pickup requests matching criteria", operationId = "listStorePickupShipments")
    public CustomerShipmentsResponse listStorePickupShipments(@Parameter(description = "Store id to filter on", example = "7859")
                                                              @RequestParam(required = false) final Integer storeId,
                                                              @Parameter(description = "Status to filter on", example = "CREATED")
                                                              @RequestParam(required = false) final ShipmentItemStatus status,
                                                              @Parameter(description = "Full text search by order number or name", example = "John Doe")
                                                              @RequestParam(required = false) final String searchInput,
                                                              @Parameter(description = "Optional from date", example = "2021-04-01")
                                                              @RequestParam(required = false) final LocalDate fromDate,
                                                              @Parameter(description = "Optional from to", example = "2021-04-10")
                                                              @RequestParam(required = false) final LocalDate toDate,
                                                              @Parameter(description = "Page number", example = "0")
                                                              @RequestParam @NotNull final Integer page,
                                                              @Parameter(description = "Page size", example = "10")
                                                              @RequestParam @Min(1) @Max(100) final Integer size,
                                                              @Parameter(description = "Sort direction", example = "ASC")
                                                              @RequestParam(required = false, defaultValue = "ASC") final Sort.Direction sortDirection) {

        log.info(">>> listStorePickupShipments storeId {}, status {}, searchInput [{}]", storeId, status, searchInput);

        final var response = customerShipmentService.listStorePickupShipments(storeId, status, searchInput, fromDate, toDate, page, size, sortDirection);

        log.info("<<< listStorePickupShipments: {}", response);

        return response;
    }

    @GetMapping(path = "{shipmentTrackingId}", produces = "application/json")
    @Operation(summary = "Get a store pickup customer shipment", operationId = "getStorePickupShipment")
    public CustomerShipmentsResponse getStorePickupShipment(@Parameter(description = "The shipments tracking id", example = "4ef308e3-7d29-4323-a0ac-3982052b498a")
                                                            @PathVariable("shipmentTrackingId") final String shipmentTrackingId) throws InputErrorException {

        log.info(">>> getStorePickupShipment {}", shipmentTrackingId);

        final var response = customerShipmentService.getStorePickupShipment(shipmentTrackingId);

        log.info("<<< getStorePickupShipment");

        return response;
    }

}
