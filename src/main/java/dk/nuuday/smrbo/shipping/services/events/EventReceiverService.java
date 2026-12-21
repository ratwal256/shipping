package dk.nuuday.smrbo.shipping.services.events;

import dk.nuuday.smrbo.events.AbstractShipmentEvent;
import dk.nuuday.smrbo.events.ShipmentStatusEvent;
import dk.nuuday.smrbo.events.ShipmentUpdatedEvent;
import dk.nuuday.smrbo.events.stock.AbstractStockEvent;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class EventReceiverService {

    private final CustomerShipmentEventReceiverService customerShipmentEventReceiverService;
    private final StoreOrderEventReceiverService storeOrderEventReceiverService;

    @KafkaListener(topics = "shipment", groupId = "shipping")
    @Transactional
    public void receiveShipmentEvents(AbstractShipmentEvent event) throws InputErrorException {
        log.info("Received event {}", event);

        customerShipmentEventReceiverService.receiveEvents(event);
        storeOrderEventReceiverService.receiveEvents(event);
    }

    @KafkaListener(topics = "stock", groupId = "shipping")
    @Transactional
    public void receiveStockEvents(AbstractStockEvent event) throws InputErrorException {
        log.info("Received event {}", event);

        customerShipmentEventReceiverService.receiveEvents(event);
    }

    @KafkaListener(topics = "postnord", groupId = "shipping")
    @Transactional
    public void receivePostnordEvents(ShipmentStatusEvent event) {
        if (event instanceof ShipmentUpdatedEvent updateEvent) {
            log.info("Received updateEvent {}", updateEvent);

            storeOrderEventReceiverService.receiveEvents(updateEvent);
        }
    }
}
