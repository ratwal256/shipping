package dk.nuuday.smrbo.shipping.mappers;

import dk.nuuday.smrbo.shipping.entities.CustomerShipment;
import dk.nuuday.smrbo.shipping.entities.CustomerShipmentItem;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.customer.StorePickupItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.StorePickupShipment;
import dk.nuuday.smrbo.shipping.utils.SerialDetailUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface CustomerShipmentsResponseMapper {

    List<StorePickupShipment> toStorePickupShipments(List<CustomerShipment> resp);

    List<StorePickupItem> toStorePickupItems(List<CustomerShipmentItem> resp);

    @Mapping(source = "reference", target = "rootReference")
    StorePickupShipment toStorePickupShipment(CustomerShipment shipment);

    @Mapping(target = "serialDetails", expression = "java(mapSerialDetails(item))")
    StorePickupItem toStorePickupShipmentItem(CustomerShipmentItem item);

    default SerialDetails mapSerialDetails(CustomerShipmentItem item) {
        if (item.getSerialNumber() != null) {
            return SerialDetailUtils.getSerialDetails(item.getSerialNumber());
        }
        return null;
    }
}
