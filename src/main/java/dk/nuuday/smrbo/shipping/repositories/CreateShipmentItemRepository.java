package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.CreateShipmentItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CreateShipmentItemRepository extends JpaRepository<CreateShipmentItem, Long> {
    @Query("SELECT csi FROM CreateShipmentItem csi WHERE csi.serialNumber = :serialNumber")
    Optional<CreateShipmentItem> findBySerialNumber(@Param("serialNumber") String serialNumber);
}
