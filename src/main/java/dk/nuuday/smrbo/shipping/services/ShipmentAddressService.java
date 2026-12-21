package dk.nuuday.smrbo.shipping.services;


import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.entities.ShipmentAddress;
import dk.nuuday.smrbo.shipping.mappers.ShipmentAddressMapper;
import dk.nuuday.smrbo.shipping.model.shipment.address.ShipmentAddressRequest;
import dk.nuuday.smrbo.shipping.model.shipment.address.ShipmentAddressResponse;
import dk.nuuday.smrbo.shipping.model.shipment.address.UpdateShipmentAddressRequest;
import dk.nuuday.smrbo.shipping.repositories.ShipmentAddressRepository;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ShipmentAddressService {
    private final ShipmentAddressRepository shipmentAddressRepository;
    private final ShipmentAddressMapper shipmentAddressMapper;
    private final Tracer tracer;

    public ShipmentAddressResponse createShipmentAddress(final ShipmentAddressRequest request) {
        log.info(">>> createShipmentAddress {}", request);
        var shipmentAddress = shipmentAddressRepository.save(shipmentAddressMapper.createShipmentStoreMap(request));
        log.info("<<< createShipmentAddress {}", request);
        return ShipmentAddressResponse.builder()
            .shipmentStores(List.of(shipmentAddress))
            .message("Shipment address created.")
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .build();
    }

    public ShipmentAddressResponse updateShipmentAddress(@NotNull final Long id, final UpdateShipmentAddressRequest request) throws InputErrorException {
        log.info(">>> updateShipmentAddress id {} request {}", id, request);
        ShipmentAddress shipmentStore = requireOne(id);
        var shipmentAddress = shipmentAddressRepository.save(shipmentAddressMapper.updateStoreRequestToStore(shipmentStore, request));
        log.info("<<< updateShipmentAddress");
        return ShipmentAddressResponse.builder()
            .shipmentStores(List.of(shipmentAddress))
            .message("Shipment address updated.")
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .build();
    }

    public ShipmentAddressResponse deleteShipmentAddress(@NotNull final Long id) throws InputErrorException {
        log.info(">>> deleteShipmentAddress {}", id);
        ShipmentAddress shipmentAddress = requireOne(id);
        shipmentAddressRepository.delete(shipmentAddress);
        log.info("<<< deleteShipmentAddress {}", id);
        return ShipmentAddressResponse.builder()
            .shipmentStores(Collections.emptyList())
            .message("Shipment address deleted.")
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .build();
    }

    public ShipmentAddressResponse getAllShipmentAddresses() {
        log.info(">>> getAllShipmentAddresses");
        var responseMessage = "Shipment addresses found.";
        var addresses = shipmentAddressRepository.findAll();
        log.info("<<< getAllShipmentAddresses");
        if (addresses.isEmpty()) {
            responseMessage = "No shipment addresses found.";
        }
        return ShipmentAddressResponse.builder()
            .shipmentStores(addresses)
            .message(responseMessage)
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .build();
    }

    public ShipmentAddressResponse getShipmentAddress(final Long id) {
        log.info(">>> getShipmentAddress");
        var shipmentStoreById = shipmentAddressRepository.findById(id);
        log.info("<<< getShipmentAddress");
        if (shipmentStoreById.isPresent()) {
            return ShipmentAddressResponse.builder()
                .shipmentStores(List.of(shipmentStoreById.get()))
                .message("Shipment address found.")
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .build();
        }
        return ShipmentAddressResponse.builder()
            .message("Shipment address not found.")
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .build();
    }

    private ShipmentAddress requireOne(final Long id) throws InputErrorException {
        return shipmentAddressRepository.findById(id)
            .orElseThrow(() -> new InputErrorException("Record not found: " + id));
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
