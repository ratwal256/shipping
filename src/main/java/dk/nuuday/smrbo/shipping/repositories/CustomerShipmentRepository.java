package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.CustomerShipment;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Repository
public interface CustomerShipmentRepository extends CrudRepository<CustomerShipment, String>, JpaSpecificationExecutor<CustomerShipment> {
    CustomerShipment findCustomerShipmentByShipmentReference(String shipmentReference);

    List<CustomerShipment> findByShipmentReferenceIn(Collection<String> shipmentReferences);

    CustomerShipment findCustomerShipmentByReference(String reference);

    default Page<CustomerShipment> findItems(Integer storeId,
                                             ShipmentItemStatus status,
                                             String searchInput,
                                             LocalDate fromDate,
                                             LocalDate toDate,
                                             PageRequest page) {
        return findAll(
            (customerShipment, query, criteriaBuilder) -> {

                query.distinct(true);
                var items = customerShipment.join("items");

                List<Predicate> predicates = new ArrayList<>();

                if (storeId != null) {
                    predicates.add(criteriaBuilder.equal(customerShipment.get("storeId"), storeId));
                }

                if (fromDate != null) {
                    predicates.add(criteriaBuilder.greaterThanOrEqualTo(customerShipment.get("createdAt"), fromDate));
                }

                if (toDate != null) {
                    predicates.add(criteriaBuilder.lessThanOrEqualTo(customerShipment.get("createdAt"), toDate));
                }

                if (searchInput != null) {
                    var customerName = criteriaBuilder.like(
                        criteriaBuilder.lower(customerShipment.get("customerName")),
                        criteriaBuilder.lower(criteriaBuilder.literal("%" + searchInput + "%")));

                    var quoteNumber = criteriaBuilder.like(
                        customerShipment.get("quoteNumber"),
                        criteriaBuilder.literal("%" + searchInput + "%"));

                    var reference = criteriaBuilder.like(
                        criteriaBuilder.lower(customerShipment.get("reference")),
                        criteriaBuilder.lower(criteriaBuilder.literal("%" + searchInput + "%")));


                    predicates.add(criteriaBuilder.or(customerName, quoteNumber,reference));

                }
                if (status != null) {
                    predicates.add(criteriaBuilder.equal(items.get("status"), status));
                }

                return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
            }
            , page);
    }
}
