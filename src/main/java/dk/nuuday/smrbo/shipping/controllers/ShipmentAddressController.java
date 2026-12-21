package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.shipping.model.shipment.address.ShipmentAddressRequest;
import dk.nuuday.smrbo.shipping.model.shipment.address.ShipmentAddressResponse;
import dk.nuuday.smrbo.shipping.model.shipment.address.UpdateShipmentAddressRequest;
import dk.nuuday.smrbo.shipping.services.ShipmentAddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = {"/v1/shipment-address"})
@Tag(name = "ShipmentAddress")
@RequiredArgsConstructor
@Slf4j
@Validated
public class ShipmentAddressController {

    private final ShipmentAddressService shipmentAddressService;

    @PostMapping(produces = "application/json")
    @Operation(description = "Create a new shipment address", operationId = "createShipmentAddress")
    public ResponseEntity<ShipmentAddressResponse> createShipmentAddress(@RequestBody @Valid final ShipmentAddressRequest request) {

        return ResponseEntity.ok(shipmentAddressService.createShipmentAddress(request));
    }

    @PutMapping(path = "{id}", produces = "application/json")
    @Operation(description = "Update a shipment address", operationId = "updateShipmentAddress")
    public ResponseEntity<ShipmentAddressResponse> updateShipmentAddress(@Parameter(description = "Id of a shipment store", example = "1", required = true)
                                                                         @PathVariable @NotNull final Long id,
                                                                         @RequestBody @Valid final UpdateShipmentAddressRequest request) throws InputErrorException {

        return ResponseEntity.ok(shipmentAddressService.updateShipmentAddress(id, request));
    }

    @DeleteMapping(path = "{id}", produces = "application/json")
    @Operation(description = "Delete a shipment address", operationId = "deleteShipmentAddress")
    public ResponseEntity<ShipmentAddressResponse> deleteShipmentAddress(@Parameter(description = "Id of a Shipment Store", example = "1", required = true)
                                                                         @PathVariable final Long id) throws InputErrorException {

        return ResponseEntity.ok(shipmentAddressService.deleteShipmentAddress(id));
    }

    @GetMapping(produces = "application/json")
    @Operation(description = "Return all shipment addresses", operationId = "getAllShipmentAddresses")
    public ResponseEntity<ShipmentAddressResponse> getAllShipmentAddresses() {

        return ResponseEntity.ok(shipmentAddressService.getAllShipmentAddresses());
    }

    @GetMapping(path = "{id}", produces = "application/json")
    @Operation(description = "Get shipment address by id", operationId = "getShipmentAddress")
    public ResponseEntity<ShipmentAddressResponse> getShipmentAddress(@Parameter(description = "Get Store by Id", example = "1", required = true)
                                                                      @PathVariable final Long id) {

        return ResponseEntity.ok(shipmentAddressService.getShipmentAddress(id));
    }
}
