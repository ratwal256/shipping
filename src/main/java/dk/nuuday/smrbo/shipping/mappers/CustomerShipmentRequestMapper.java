package dk.nuuday.smrbo.shipping.mappers;

import dk.nuuday.smrbo.events.OrderCancelledEvent;
import dk.nuuday.smrbo.model.iris.ChargeAccount;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.model.iris.DeliveryDetails;
import dk.nuuday.smrbo.model.iris.OrderLine;
import dk.nuuday.smrbo.shipping.entities.CustomerDeliveryAddress;
import dk.nuuday.smrbo.shipping.entities.CustomerShipment;
import dk.nuuday.smrbo.shipping.entities.CustomerShipmentItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentRequest;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryItemResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryMethod;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ValueMapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface CustomerShipmentRequestMapper {

    @Mapping(source = "shipmentTrackingId", target = "reference")
    @Mapping(target = "serviceNumber", expression = "java(303101)")
    @Mapping(source = "deliveryItems", target = "orderLines")
    @Mapping(source = "deliveryDetails", target = "deliveryDetails")
    @Mapping(source = "customerDetails", target = "customerDetails")
    @Mapping(target = "deliveryDetails.locationNumber", expression = "java(0)")
    @Mapping(source = "deliveryMethod", target = "deliveryDetails.deliveryMethod")
    @Mapping(target = "orderType", expression = "java(dk.nuuday.smrbo.model.iris.CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER)")
    @Mapping(target = "crmCustomerNumber", ignore = true)
    @Mapping(target = "textLines", ignore = true)
    @Mapping( source = "retryFlag", target = "retryFlag" )
    CreateOrderRequest shipmentToOrderRequest(CustomerShipmentRequest request);

    default ChargeAccount createChargeAccount() {
        return new ChargeAccount()
            .geographicalCode("000000")
            .projectNumber("00000")
            .productService("000000")
            .activity(921000)
            .financialCode(8220)
            .typeOfWork(1);
    }

    @ValueMapping(source = "STORE_PICKUP", target = MappingConstants.NULL)
    DeliveryDetails.DeliveryMethodEnum fromDeliveryMethod(DeliveryMethod deliveryMethod);

    @Mapping(target = "deliveryDate", ignore = true)
    @Mapping(target = "quantity", expression = "java(1)")
    @Mapping(target = "chargeAccount", expression = "java(createChargeAccount())")
    @Mapping(target = "additionalLineText", source = "additionalText")
    OrderLine deliveryItemToOrderLine(DeliveryItem deliveryItem);

    @Mapping(target = "status", expression = "java(dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus.CREATED)")
    @Mapping(target = "quantity", expression = "java(1)")
    CustomerShipmentItem deliveryItemToShipmentItem(DeliveryItem deliveryItem);

    List<CustomerShipmentItem> deliveryItemsToCustomerShipmentItems(List<DeliveryItem> deliveryItems);

    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "items", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "cancelledAt", ignore = true)
    @Mapping(target = "customerName", source = "customerDetails.name")
    @Mapping(target = "customerEmail", source = "customerDetails.email")
    @Mapping(target = "customerMobileNumber", source = "customerDetails.mobileNumber")
    @Mapping(source = "rootReference", target = "reference")
    @Mapping(source = "shipmentTrackingId", target = "shipmentReference")
    @Mapping(source = "callbackURL", target = "callbackUrl")
    @Mapping(target = "partialDeliveryAllowed", source = "deliveryDetails.partialDeliveryAllowed")
    @Mapping(target = "quoteNumber", source = "quoteNumber")
    @Mapping(target = "dropPointId", source = "deliveryDetails.dropPointId")
    CustomerShipment requestToCustomerShipment(CustomerShipmentRequest customerShipmentRequest);

    List<DeliveryItemResponse> deliveryItemsFromCustomerShipmentItems(List<CustomerShipmentItem> items);

    DeliveryItemResponse deliveryItemFromCustomerShipmentItem(CustomerShipmentItem item);

    List<OrderCancelledEvent.CancelledOrderLine> deliveryItemsToOrderLines(List<CustomerShipmentItem> items);

    OrderCancelledEvent.CancelledOrderLine customerShipmentItemToCancelledOrderLine(CustomerShipmentItem item);

    @Mapping(target = "addressLine1", source = "deliveryDetails.deliveryAddress.addressLine1")
    @Mapping(target = "addressLine2", source = "deliveryDetails.deliveryAddress.addressLine2")
    @Mapping(target = "addressLine3", source = "deliveryDetails.deliveryAddress.addressLine3")
    @Mapping(target = "addressLine4", source = "deliveryDetails.deliveryAddress.addressLine4")
    @Mapping(target = "addressLine5", source = "deliveryDetails.deliveryAddress.addressLine5")
    @Mapping(source = "rootReference", target = "rootReference")
    @Mapping(source = "shipmentTrackingId", target = "shipmentReference")
    @Mapping(target = "quoteNumber", source = "quoteNumber")
    CustomerDeliveryAddress requestToCustomerDeliveryAddress(CustomerShipmentRequest customerShipmentRequest);


}
