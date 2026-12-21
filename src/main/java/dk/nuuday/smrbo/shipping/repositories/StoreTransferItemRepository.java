package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.StoreTransferItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StoreTransferItemRepository extends JpaRepository<StoreTransferItem, Long> {

    @Query("""
        SELECT sti
        FROM StoreTransferItem sti, Shipment s
        WHERE sti.shipment = s
            AND :identifier MEMBER OF sti.serialNumbers
            AND sti.receivedQuantity IS NULL
            AND s.storeId = :storeId
        ORDER BY sti.id DESC
        """)
    List<StoreTransferItem> findStoreTransferItemBySerialNumber(@Param("identifier") String identifier, @Param("storeId") Integer storeId);
}
