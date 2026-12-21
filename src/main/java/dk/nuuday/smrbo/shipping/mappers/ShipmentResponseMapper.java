package dk.nuuday.smrbo.shipping.mappers;

import dk.nuuday.smrbo.model.iris.CancelOrderResponse;
import dk.nuuday.smrbo.model.iris.CreateOrderResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryItemResponse;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ShipmentResponseMapper {
    CustomerShipmentResponse toShipmentResponse(CreateOrderResponse response);

    CustomerShipmentResponse toShipmentResponse(CancelOrderResponse response);

    List<DeliveryItemResponse> deliveryItemsToRespose(List<DeliveryItem> items);
}
