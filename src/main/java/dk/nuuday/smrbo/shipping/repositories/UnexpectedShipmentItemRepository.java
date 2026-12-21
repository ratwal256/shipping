package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.Shipment;
import dk.nuuday.smrbo.shipping.entities.UnexpectedShipmentItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UnexpectedShipmentItemRepository extends JpaRepository<UnexpectedShipmentItem, Long> {
    UnexpectedShipmentItem findByShipmentAndItemNumber(final Shipment shipment, final String itemNumber);
}
