package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.StoreOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StoreOrderItemRepository extends JpaRepository<StoreOrderItem, String> {
    StoreOrderItem findStoreOrderItemByReference(String reference);

    @Query("""
            SELECT s FROM StoreOrderItem s
            WHERE s.storeOrder.storeId = :storeId
                AND s.quantity > s.quantityShipped
        """)
    List<StoreOrderItem> findStoreOrderItemsNotShipped(Integer storeId);

    @Query(value = """
    SELECT soi.store_order, so.requisition_number, soi.item_number, soi.quantity, soi.created_at , soi.status
    FROM store_order_item soi
    JOIN store_order so ON soi.store_order = so.reference
    WHERE so.store_id = :storeId
      AND soi.item_number = :itemNumber
      AND soi.status IN (:activeStatuses)
""", nativeQuery = true)
    List<Object[]> findActiveOrderItemsByStoreAndItem(
        @Param("storeId") Integer storeId,
        @Param("itemNumber") String itemNumber,
        @Param("activeStatuses") List<String> activeStatuses);
}
