package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.CreateShipmentNonSpecificItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CreateShipmentNonSpecificItemRepository extends JpaRepository<CreateShipmentNonSpecificItem, Long> {
}
