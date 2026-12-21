package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.DistributionOrder;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderStatus;
import jakarta.persistence.criteria.Predicate;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Repository
public interface DistributionOrderRepository extends JpaRepository<DistributionOrder, Long>, JpaSpecificationExecutor<DistributionOrder> {
    default Page<DistributionOrder> getDistributionOrders(String searchInput,
                                                          String itemGroupId,
                                                          LocalDate fromDate,
                                                          LocalDate toDate,
                                                          PageRequest page) {
        return findAll(
            (distributionOrder, query, criteriaBuilder) -> {

                query.distinct(true);

                List<Predicate> predicates = new ArrayList<>();

                if (NumberUtils.isDigits(searchInput)) {
                    var orderNumber = criteriaBuilder.equal(distributionOrder.get("id"), Long.valueOf(searchInput));
                    var itemNumber = criteriaBuilder.equal(distributionOrder.get("itemNumber"), searchInput);
                    predicates.add(criteriaBuilder.or(orderNumber, itemNumber));
                } else if (searchInput != null) {
                    predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(distributionOrder.get("itemDescription")),
                        criteriaBuilder.lower(criteriaBuilder.literal("%" + searchInput + "%"))));
                }

                if (fromDate != null) {
                    predicates.add(criteriaBuilder.greaterThanOrEqualTo(distributionOrder.get("createdAt"), fromDate));
                }

                if (toDate != null) {
                    predicates.add(criteriaBuilder.lessThanOrEqualTo(distributionOrder.get("createdAt"), toDate));
                }

                if (itemGroupId != null) {
                    predicates.add(criteriaBuilder.equal(distributionOrder.get("itemGroupId"), itemGroupId));
                }

                return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
            }
            , page);
    }

    List<DistributionOrder> findAllByStatus(DistributionOrderStatus status);
}
