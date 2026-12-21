package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.CustomerDeliveryAddress;
import org.springframework.data.jpa.repository.JpaRepository;


public interface CustomerDeliveryAddressRepository extends JpaRepository<CustomerDeliveryAddress, String> {

}
