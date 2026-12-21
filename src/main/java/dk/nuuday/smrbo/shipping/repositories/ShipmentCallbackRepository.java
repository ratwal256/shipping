package dk.nuuday.smrbo.shipping.repositories;

import dk.nuuday.smrbo.shipping.entities.ShipmentCallback;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ShipmentCallbackRepository extends CrudRepository<ShipmentCallback, Long> {

    @Query(value = """
        SELECT *
        FROM shipment_callback
        WHERE retry_count < 17 AND last_modified_at <
              NOW() AT TIME ZONE 'Europe/Copenhagen' -
              CASE
                  WHEN retry_count = 1 THEN INTERVAL '10 SECONDS'
                  WHEN retry_count = 2 THEN INTERVAL '2 MINUTES'
                  WHEN retry_count = 3 THEN INTERVAL '5 MINUTES'
                  WHEN retry_count = 4 THEN INTERVAL '10 MINUTES'
                  WHEN retry_count = 5 THEN INTERVAL '15 MINUTES'
                  WHEN retry_count = 6 THEN INTERVAL '20 MINUTES'
                  WHEN retry_count = 7 THEN INTERVAL '25 MINUTES'
                  WHEN retry_count = 8 THEN INTERVAL '30 MINUTES'
                  WHEN retry_count = 9 THEN INTERVAL '40 MINUTES'
                  WHEN retry_count = 10 THEN INTERVAL '50 MINUTES'
                  WHEN retry_count = 11 THEN INTERVAL '60 MINUTES'
                  WHEN retry_count = 12 THEN INTERVAL '70 MINUTES'
                  WHEN retry_count = 13 THEN INTERVAL '80 MINUTES'
                  WHEN retry_count = 14 THEN INTERVAL '90 MINUTES'
                  WHEN retry_count = 15 THEN INTERVAL '120 MINUTES'
                  WHEN retry_count = 16 THEN INTERVAL '250 MINUTES'
              END""", nativeQuery = true)
    List<ShipmentCallback> findByRetryCountAndLastModifiedAt();
}
