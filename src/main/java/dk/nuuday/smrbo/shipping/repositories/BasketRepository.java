package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.Basket;
import dk.nuuday.smrbo.shipping.model.basket.BasketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BasketRepository extends JpaRepository<Basket, Long> {
    Optional<Basket> findFirstByStoreIdAndStatus(Integer storeId, BasketStatus status);

    List<Basket> findAllByStatus(BasketStatus status);
}
