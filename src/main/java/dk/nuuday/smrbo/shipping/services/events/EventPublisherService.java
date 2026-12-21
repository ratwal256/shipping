package dk.nuuday.smrbo.shipping.services.events;

import dk.nuuday.smrbo.events.ShipmentStatusSubscriptionRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class EventPublisherService {

    private final KafkaTemplate<String, ShipmentStatusSubscriptionRequest> kafkaShipmentTemplate;

    public void subscribeToPostnordTrackAndTrace(final ShipmentStatusSubscriptionRequest request) {
        log.info(">>> subscribeToPostnordTrackAndTrace, items {} ", request);
        kafkaShipmentTemplate.send("postnord", request);
        log.info("<<< subscribeToPostnordTrackAndTrace, done ");
    }
}
