package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.ShipmentAddress;
import dk.nuuday.smrbo.shipping.model.shipment.address.DeliveryNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ShipmentAddressRepository extends JpaRepository<ShipmentAddress, Long> {
    List<ShipmentAddress> findAllByDeliveryNote(DeliveryNote deliveryNote);
}
