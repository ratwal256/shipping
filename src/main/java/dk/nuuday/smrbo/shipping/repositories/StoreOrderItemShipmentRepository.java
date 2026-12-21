package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.StoreOrderItem;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItemShipment;
import dk.nuuday.smrbo.shipping.model.shipment.store.ItemEnRoute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StoreOrderItemShipmentRepository extends JpaRepository<StoreOrderItemShipment, Long> {

    @Query("""
            SELECT s FROM StoreOrderItemShipment s
            WHERE s.storeOrderItem = :storeOrderItem
                AND (s.quantity > SIZE(s.serialNumbers) OR s.shippedQuantity IS NULL)
        """)
    List<StoreOrderItemShipment> findStoreOrderItemShipmentForSerialAdd(StoreOrderItem storeOrderItem);

    @Query("""
            SELECT s FROM StoreOrderItemShipment s
            WHERE s.storeOrderItem = :storeOrderItem
                AND s.shippedQuantity IS NULL
        """)
    StoreOrderItemShipment findStoreOrderItemShipmentForShipment(StoreOrderItem storeOrderItem);

    @Query("""
            SELECT s FROM StoreOrderItemShipment s
            WHERE s.storeOrderItem = :storeOrderItem
                AND s.quantity IS NULL
        """)
    StoreOrderItemShipment findStoreOrderItemShipmentForOrderShipped(StoreOrderItem storeOrderItem);

    Optional<StoreOrderItemShipment> findStoreOrderItemShipmentBySerialNumbersContaining(String serialNumber);

    @Query("""
            SELECT s FROM StoreOrderItemShipment s
            WHERE s.storeOrderItem = :storeOrderItem
        """)
    List<StoreOrderItemShipment> findStoreOrderItemShipmentFromStoreOrderItem(StoreOrderItem storeOrderItem);

    @Query("""
        SELECT so.storeId AS storeId,sis.itemNumber AS itemNumber,sis.quantity - COALESCE((
                                            SELECT SUM(sois.receivedQuantity)
                                            FROM StoreOrderItemShipment sois
                                            WHERE sois.storeOrderItem = sis
                                        ), 0) AS remainingQuantity FROM
                                        StoreOrder so, StoreOrderItem sis WHERE
                                        sis.storeOrder = so
                                        AND sis.itemNumber IN (:itemNumbers)
                                        AND so.storeId IN (:storeIds)
        """)
    List<ItemEnRoute> findAllItemsEnRoute(@Param("storeIds") List<Integer> storeIds,
                                          @Param("itemNumbers") List<String> itemNumbers);
}
