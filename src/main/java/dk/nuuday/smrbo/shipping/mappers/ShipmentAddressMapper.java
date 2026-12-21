package dk.nuuday.smrbo.shipping.mappers;


import dk.nuuday.smrbo.shipping.entities.ShipmentAddress;
import dk.nuuday.smrbo.shipping.model.shipment.address.ShipmentAddressRequest;
import dk.nuuday.smrbo.shipping.model.shipment.address.UpdateShipmentAddressRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ShipmentAddressMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    ShipmentAddress createShipmentStoreMap(ShipmentAddressRequest request);

    default ShipmentAddress updateStoreRequestToStore(ShipmentAddress shipmentAddress, UpdateShipmentAddressRequest request) {
        if (request.getAoId() != null) {
            shipmentAddress.setAoId(request.getAoId());
        }
        if (request.getName() != null) {
            shipmentAddress.setName(request.getName());
        }
        if (request.getDescription() != null) {
            shipmentAddress.setDescription(request.getDescription());
        }
        if (request.getAddress1() != null) {
            shipmentAddress.setAddress1(request.getAddress1());
        }
        if (request.getAddress2() != null) {
            shipmentAddress.setAddress2(request.getAddress2());
        }
        if (request.getCity() != null) {
            shipmentAddress.setCity(request.getCity());
        }
        if (request.getPostal() != null) {
            shipmentAddress.setPostal(request.getPostal());
        }
        if (request.getEmail() != null) {
            shipmentAddress.setEmail(request.getEmail());
        }
        if (request.getPhone() != null) {
            shipmentAddress.setPhone(request.getPhone());
        }
        if (request.getDeliveryNote() != null) {
            shipmentAddress.setDeliveryNote(request.getDeliveryNote());
        }
        if (request.getEvent() != null) {
            shipmentAddress.setEvent(request.getEvent());
        }
        return shipmentAddress;
    }
}
