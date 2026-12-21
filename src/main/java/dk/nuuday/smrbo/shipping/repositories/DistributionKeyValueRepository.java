package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.DistributionKeyValue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface DistributionKeyValueRepository extends JpaRepository<DistributionKeyValue, Long>, JpaSpecificationExecutor<DistributionKeyValue> {

}
