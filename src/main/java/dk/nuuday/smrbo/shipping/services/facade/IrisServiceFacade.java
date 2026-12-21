package dk.nuuday.smrbo.shipping.services.facade;

import dk.nuuday.smrbo.iris.IrisItemCatalogApi;
import dk.nuuday.smrbo.iris.IrisOrderApi;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.model.iris.CreateOrderResponse;
import dk.nuuday.smrbo.model.iris.IrisItem;
import dk.nuuday.smrbo.model.iris.IrisItemCatalogResponse;
import dk.nuuday.smrbo.model.iris.IrisOrderResponse;
import dk.nuuday.smrbo.shipping.mappers.CustomerShipmentRequestMapper;
import dk.nuuday.smrbo.shipping.mappers.ShipmentResponseMapper;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentRequest;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.time.LocalDate;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class IrisServiceFacade {
    private final IrisOrderApi orderApi;
    private final CustomerShipmentRequestMapper requestMapper;
    private final ShipmentResponseMapper responseMapper;
    private final IrisItemCatalogApi irisItemCatalogApi;

    public CustomerShipmentResponse createCustomerShipment(final CustomerShipmentRequest customerShipmentRequest) {
        final var request = requestMapper.shipmentToOrderRequest(customerShipmentRequest);

        final var deliveryDetails = customerShipmentRequest.getDeliveryDetails();
        if (deliveryDetails.getRequestedDeliveryDate() == null || deliveryDetails.getRequestedDeliveryDate().isBefore(LocalDate.now())) {
            log.info("Overriding requested delivery date to today since it was {}", deliveryDetails.getRequestedDeliveryDate());
            deliveryDetails.setRequestedDeliveryDate(LocalDate.now());
        }

        request.getOrderLines().forEach(orderLine -> orderLine.setDeliveryDate(deliveryDetails.getRequestedDeliveryDate()));

        return responseMapper.toShipmentResponse(orderApi.createOrder(request));
    }

    public CustomerShipmentResponse cancelCustomerShipment(final String reference) {
        return responseMapper.toShipmentResponse(orderApi.cancelOrder(reference));
    }

    public CreateOrderResponse createOrder(final CreateOrderRequest createOrderRequest) {
        return orderApi.createOrder(createOrderRequest);
    }
    @Cacheable(value = "iris_item_itemnumber", key = "#itemNumber")
    public Optional<IrisItem> getIrisItemByItemNumber(final String itemNumber) {
        log.info("Iris get");
        try {
            final var irisItemByItemNumber = irisItemCatalogApi.findIrisItemByItemNumber(itemNumber);
            log.info("irisItemByItemNumber: {} - {}", itemNumber, irisItemByItemNumber.getResult());
            if (irisItemByItemNumber.getResult() == IrisItemCatalogResponse.ResultEnum.SUCCESS
                && irisItemByItemNumber.getIrisItems().size() == 1) {
                return Optional.of(irisItemByItemNumber.getIrisItems().getFirst());
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.NOT_FOUND) {
                log.error("Failed to get product catalog item {}", itemNumber, e);
            }
        }
        return Optional.empty();
    }

    public IrisOrderResponse getIrisOrderByReference(final String reference) {
        try {
            log.warn("Iris order found for reference: {}", reference);
            return orderApi.getIrisOrderByReference(reference);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                log.warn("Iris order not found for reference: {}", reference);
                return null;
            }
            log.error("Failed to get Iris order for reference: {}", reference, e);
            throw e;
        }
    }
}
