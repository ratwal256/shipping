package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.CreateShipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CreateShipmentRepository extends JpaRepository<CreateShipment, Long> {
    @Query("""
            SELECT cs
            FROM CreateShipment cs
            WHERE cs.storeId = :storeId
            AND cs.createdBy = :createdBy
            AND cs.completedAt IS NULL
            ORDER BY cs.createdAt DESC
        """)
    List<CreateShipment> findActiveCreateShipment(@Param("storeId") Integer storeId, @Param("createdBy") String createdBy);

    Optional<CreateShipment> findByTrackingNumber(String trackingNumber);
}
