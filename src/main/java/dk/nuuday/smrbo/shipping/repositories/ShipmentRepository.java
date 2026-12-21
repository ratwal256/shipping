package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.Shipment;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Repository
public interface ShipmentRepository extends JpaRepository<Shipment, Long>, JpaSpecificationExecutor<Shipment> {
    Shipment findShipmentByTrackingNumber(String trackingNumber);

    List<Shipment> findShipmentsByStoreIdAndStatusIsIn(Integer storeId, List<StoreShipmentStatus> shipmentStatus);

    List<Shipment> findShipmentsBySenderStoreIdAndStatusIsIn(Integer senderStoreId, List<StoreShipmentStatus> shipmentStatus);
    List<Shipment> findByStatusNotIn(List<StoreShipmentStatus> excludedStatuses);


    default Page<Shipment> getShipmentList(Integer storeId,
                                           StoreShipmentStatus status,
                                           LocalDate fromDate,
                                           LocalDate toDate,
                                           Pageable page) {
        return findAll(
            (shipment, query, criteriaBuilder) -> {

                List<Predicate> predicates = new ArrayList<>();

                predicates.add(criteriaBuilder.or(
                    criteriaBuilder.equal(shipment.get("storeId"), storeId),
                    criteriaBuilder.equal(shipment.get("senderStoreId"), storeId)
                ));

                if (fromDate != null) {
                    predicates.add(criteriaBuilder.greaterThanOrEqualTo(shipment.get("createdAt"), fromDate));
                }

                if (toDate != null) {
                    predicates.add(criteriaBuilder.lessThanOrEqualTo(shipment.get("createdAt"), toDate));
                }

                if (status != null) {
                    predicates.add(criteriaBuilder.equal(shipment.get("status"), status));
                }

                return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
            }
            , page);
    }
}
