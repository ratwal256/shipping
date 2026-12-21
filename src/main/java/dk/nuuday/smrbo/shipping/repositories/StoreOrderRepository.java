package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.StoreOrder;
import jakarta.persistence.criteria.Predicate;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Repository
public interface StoreOrderRepository extends JpaRepository<StoreOrder, String>, JpaSpecificationExecutor<StoreOrder> {
    StoreOrder findStoreOrderByReference(String reference);

    List<StoreOrder> findByReferenceIn(List<String> references);
    default Page<StoreOrder> getOrderHistory(@Param("storeId") Integer storeId,
                                             @Param("searchInput") String searchInput,
                                             @Param("fromDate") LocalDate fromDate,
                                             @Param("toDate") LocalDate toDate,
                                             PageRequest page) {
        return findAll(
            (storeOrder, query, criteriaBuilder) -> {

                query.distinct(true);

                var storeOrderItems = storeOrder.join("items");

                List<Predicate> predicates = new ArrayList<>();
                if (storeId != null) {
                    predicates.add(criteriaBuilder.equal(storeOrder.get("storeId"), storeId));
                }

                if (NumberUtils.isDigits(searchInput)) {
                    var requisitionNumber = criteriaBuilder.equal(storeOrder.get("requisitionNumber"), Long.valueOf(searchInput));
                    var itemNumber = criteriaBuilder.equal(storeOrderItems.get("itemNumber"), searchInput);
                    predicates.add(criteriaBuilder.or(requisitionNumber, itemNumber));
                } else if (searchInput != null) {
                    predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(storeOrderItems.get("description")),
                        criteriaBuilder.lower(criteriaBuilder.literal("%" + searchInput + "%"))));
                }

                if (fromDate != null) {
                    predicates.add(criteriaBuilder.greaterThanOrEqualTo(storeOrder.get("createdAt"), fromDate));
                }

                if (toDate != null) {
                    predicates.add(criteriaBuilder.lessThanOrEqualTo(storeOrder.get("createdAt"), toDate));
                }

                return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
            }
            , page);
    }
}
