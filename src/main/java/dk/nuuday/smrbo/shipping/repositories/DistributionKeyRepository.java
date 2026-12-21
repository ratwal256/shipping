package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.DistributionKey;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DistributionKeyRepository extends JpaRepository<DistributionKey, Long>, JpaSpecificationExecutor<DistributionKey> {
    List<DistributionKey> findAllByNameAndAndType(String name, DistributionKeyType type);

    @Query("""
        SELECT dis
        FROM DistributionKey dis
        WHERE (:name IS NULL OR  dis.name  ilike :name)
        AND (:type IS NULL OR dis.type=:type)
        """)
    Page<DistributionKey> listDistributionKeys(@Param("name") final String name,
                                               @Param("type") final DistributionKeyType keyType,
                                               final Pageable pageable);


}
