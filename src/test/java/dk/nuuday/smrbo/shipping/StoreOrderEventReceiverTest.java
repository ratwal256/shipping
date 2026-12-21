package dk.nuuday.smrbo.shipping;

import dk.nuuday.smrbo.events.AbstractShipmentEvent;
import dk.nuuday.smrbo.events.OrderAcceptedEvent;
import dk.nuuday.smrbo.events.OrderLineDelayedEvent;
import dk.nuuday.smrbo.events.OrderLineSerialInfoEvent;
import dk.nuuday.smrbo.events.OrderLineTrackAndTraceEvent;
import dk.nuuday.smrbo.events.OrderRejectedEvent;
import dk.nuuday.smrbo.events.OrderShippedEvent;
import dk.nuuday.smrbo.events.ShipmentUpdatedEvent;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItemShipment;
import dk.nuuday.smrbo.shipping.model.ShipmentType;
import dk.nuuday.smrbo.shipping.model.basket.BasketResponse;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipment;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import dk.nuuday.smrbo.shipping.repositories.BasketItemRepository;
import dk.nuuday.smrbo.shipping.repositories.BasketRepository;
import dk.nuuday.smrbo.shipping.repositories.ShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.testcontainers.shaded.org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class StoreOrderEventReceiverTest extends BaseTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private KafkaTemplate<String, AbstractShipmentEvent> kafkaTemplate;

    @Autowired
    private KafkaTemplate<String, ShipmentUpdatedEvent> kafkaTemplatePostNord;

    @Autowired
    private StoreOrderRepository storeOrderRepository;

    @Autowired
    private StoreOrderItemRepository storeOrderItemRepository;

    @Autowired
    private ShipmentRepository shipmentRepository;

    @Autowired
    private BasketRepository basketRepository;

    @Autowired
    private BasketItemRepository basketItemRepository;
    @Autowired
    private StoreOrderItemShipmentRepository storeOrderItemShipmentRepository;

    @BeforeEach
    void cleanupBeforeEachTest() {
        basketItemRepository.deleteAll();
        basketRepository.deleteAll();
        storeOrderItemRepository.deleteAll();
        storeOrderRepository.deleteAll();
        storeOrderItemShipmentRepository.deleteAll();
        shipmentRepository.deleteAll();

        stubFor(post(urlEqualTo("/mockFrontendNotifierService/send-to-store"))
            .withRequestBody(containing("payload"))
            .withRequestBody(containing("update"))
            .withRequestBody(containing("storeId"))
            .withRequestBody(containing("type"))
            .withRequestBody(containing("workTasks"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("OK")));
    }

    @Test
    @DisplayName("Update shipment after events are received")
    void receiveOrderUpdateEvents() throws IOException {

        mockGetStore(7859);

        mockGetItemDetails("601575");

        var addResponse = template.exchange("/v1/basket/7859/601575?quantity=2", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(addResponse).isNotNull();
        assertThat(addResponse.getBody()).isNotNull();
        assertThat(addResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        stubFor(post(urlEqualTo("/mockIris/v1/order"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/ordersent.json"))));

        template.exchange("/v1/jobs/convert-baskets-to-orders?force=true", HttpMethod.POST, null, String.class);

        assertThat(storeOrderRepository.findAll()).hasSize(1);
        assertThat(storeOrderItemRepository.findAll()).hasSize(1);

        final var storeOrder = storeOrderRepository.findAll().get(0);
        var storeOrderItem = storeOrder.getItems().get(0);

        final var itemReference = storeOrderItem.getReference();

        OrderAcceptedEvent event = OrderAcceptedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .requisitionNumber(100000)
            .orderLines(List.of(OrderAcceptedEvent.AcceptedOrderLine.builder()
                .reference(storeOrderItem.getReference())
                .deliveryDate(LocalDate.of(2025, 4, 1))
                .requisitionLineNumber(1)
                .build()))
            .build();

        kafkaTemplate.send("shipment", event);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(storeOrderRepository.findStoreOrderByReference(storeOrder.getReference()).getRequisitionNumber()).isNotNull());

        var storeOrderUpdated = storeOrderRepository.findAll().get(0);
        storeOrderItem = storeOrderUpdated.getItems().get(0);

        assertThat(storeOrderUpdated.getRequisitionNumber()).isEqualTo(100000);
        assertThat(storeOrderItem.getExpectedDeliveryDate()).isEqualTo(LocalDate.of(2025, 4, 1));
        assertThat(storeOrderUpdated.getUpdatedAt()).isAfter(storeOrderUpdated.getCreatedAt());
        assertThat(storeOrderItem.getUpdatedAt()).isAfter(storeOrderItem.getCreatedAt());
        assertThat(storeOrderItem.getStatus()).isEqualTo(ShipmentItemStatus.ACCEPTED);

        OrderLineDelayedEvent orderLineDelayedEvent = OrderLineDelayedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .newDeliveryDate(LocalDate.of(2026, 5, 1))
            .reference(storeOrderItem.getReference())
            .build();

        kafkaTemplate.send("shipment", orderLineDelayedEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(storeOrderItemRepository.findStoreOrderItemByReference(itemReference).getExpectedDeliveryDate()).isAfter(LocalDate.of(2025, 4, 1)));

        storeOrderUpdated = storeOrderRepository.findAll().get(0);
        storeOrderItem = storeOrderUpdated.getItems().get(0);

        assertThat(storeOrderItem.getExpectedDeliveryDate()).isEqualTo(LocalDate.of(2026, 5, 1));
        assertThat(storeOrderUpdated.getUpdatedAt()).isAfter(storeOrderUpdated.getCreatedAt());
        assertThat(storeOrderItem.getUpdatedAt()).isAfter(storeOrderItem.getCreatedAt());
        assertThat(storeOrderItem.getStatus()).isEqualTo(ShipmentItemStatus.DELAYED);

        // Send one IMEI before track & trace and one after
        OrderLineSerialInfoEvent firstOrderLineSerialInfoEvent = OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(storeOrderItem.getReference())
            .serialNumber("356133316249704")
            .build();
        kafkaTemplate.send("shipment", firstOrderLineSerialInfoEvent);

        OrderLineTrackAndTraceEvent orderLineTrackAndTraceEvent = OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(storeOrderItem.getReference())
            .trackAndTrace("357059830033445701")
            .shippedDate(LocalDate.of(2023, 4, 1))
            .quantity(2)
            .build();

        // Send two events to check that we only create 1 shipment
        kafkaTemplate.send("shipment", orderLineTrackAndTraceEvent);
        kafkaTemplate.send("shipment", orderLineTrackAndTraceEvent);

        // Send one IMEI before track & trace and one after
        OrderLineSerialInfoEvent secondOrderLineSerialInfoEvent = OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(storeOrderItem.getReference())
            .serialNumber("356133319119284")
            .build();
        kafkaTemplate.send("shipment", secondOrderLineSerialInfoEvent);

        OrderShippedEvent orderShippedEvent = OrderShippedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .shippingDate(LocalDate.now())
            .allItemsShipped(Boolean.TRUE)
            .orderLines(List.of(OrderShippedEvent.ShippedOrderLine.builder()
                .reference(storeOrderItem.getReference())
                .quantity(2)
                .quantityNotDelivered(0)
                .build()))
            .build();

        kafkaTemplate.send("shipment", orderShippedEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("357059830033445701").getStoreOrderItemShipments().get(0).getStoreOrderItem().getStatus()).isEqualTo(ShipmentItemStatus.SHIPPED));

        var shipment = shipmentRepository.findShipmentByTrackingNumber("357059830033445701");
        assertThat(shipment).isNotNull();
        assertThat(shipment.getId()).isNotNull();
        assertThat(shipment.getStoreId()).isEqualTo(7859);
        assertThat(shipment.getUpdatedAt()).isNotNull();
        assertThat(shipment.getCreatedAt()).isNotNull();
        assertThat(shipment.getTrackingNumber()).isEqualTo("357059830033445701");
        assertThat(shipment.getType()).isEqualTo(ShipmentType.FROM_WAREHOUSE);
        assertThat(shipment.getShippedDate()).isEqualTo(LocalDate.of(2023, 4, 1));

        storeOrderUpdated = storeOrderRepository.findAll().get(0);
        storeOrderItem = storeOrderUpdated.getItems().get(0);
        assertThat(storeOrderItem.getStatus()).isEqualTo(ShipmentItemStatus.SHIPPED);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("357059830033445701").getStoreOrderItemShipments().get(0).getQuantity()).isNotNull());

        var shipmentItems = shipmentRepository.findShipmentByTrackingNumber("357059830033445701").getStoreOrderItemShipments();

        assertThat(shipmentItems).hasSize(1);

        StoreOrderItemShipment storeOrderItemShipment = shipmentItems.get(0);
        assertThat(storeOrderItemShipment.getStoreOrderItem().getItemNumber()).isEqualTo("601575");
        assertThat(storeOrderItemShipment.getQuantity()).isEqualTo(2);
        assertThat(storeOrderItemShipment.getSerialNumbers()).hasSize(2);
        assertThat(storeOrderItemShipment.getSerialNumbers()).containsExactlyInAnyOrder(List.of("356133316249704", "356133319119284").toArray(new String[2]));

        assertThat(storeOrderItemShipment.getStoreOrderItem().getQuantityShipped()).isEqualTo(2);

        var unknownShipmentResponse = template.getForEntity("/v1/shipment/store/1234", StoreShipment.class);
        assertThat(unknownShipmentResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        var storeShipmentEntity = template.getForEntity("/v1/shipment/store/357059830033445701", StoreShipment.class);
        var storeShipment = storeShipmentEntity.getBody();
        assertThat(storeShipment).isNotNull();

        assertThat(storeShipment.getTrackingNumber()).isEqualTo("357059830033445701");
        assertThat(storeShipment.getItems()).hasSize(1);
        assertThat(storeShipment.getItems().get(0).getExpectedSerialDetails()).hasSize(2);

        //receive post nord service event

        ShipmentUpdatedEvent shipmentUpdatedEvent = new ShipmentUpdatedEvent();
        shipmentUpdatedEvent.setTrackingNumber("357059830033445701");
        shipmentUpdatedEvent.setLastUpdatedStatus(String.valueOf(StoreShipmentStatus.DELIVERED));
        shipmentUpdatedEvent.setDeliveryDate(LocalDate.of(2023, 12, 31).atStartOfDay());

        kafkaTemplatePostNord.send("postnord", shipmentUpdatedEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("357059830033445701")
                .getStatus().equals(StoreShipmentStatus.DELIVERED)));

        var shipmentDetails = shipmentRepository.findShipmentByTrackingNumber("357059830033445701");
        assertThat(shipmentDetails.getExpectedDeliveryDate()).isEqualTo(LocalDate.of(2023, 12, 31));
    }

    @Test
    @DisplayName("Verify that split delivery works")
    void receiveOneOrderViaMultipleShipments() throws IOException {

        mockGetStore(7859);

        mockGetItemDetails("601575");
        mockGetItemDetails("600948");

        var addResponse = template.exchange("/v1/basket/7859/601575?quantity=5", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(addResponse).isNotNull();
        assertThat(addResponse.getBody()).isNotNull();
        assertThat(addResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        addResponse = template.exchange("/v1/basket/7859/600948?quantity=10", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(addResponse).isNotNull();
        assertThat(addResponse.getBody()).isNotNull();
        assertThat(addResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        stubFor(post(urlEqualTo("/mockIris/v1/order"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/ordersent.json"))));

        template.exchange("/v1/jobs/convert-baskets-to-orders?force=true", HttpMethod.POST, null, String.class);

        assertThat(storeOrderRepository.findAll()).hasSize(1);
        assertThat(storeOrderItemRepository.findAll()).hasSize(2);

        final var storeOrder = storeOrderRepository.findAll().get(0);
        var iPhoneItem = storeOrder.getItems().stream().filter(item -> item.getItemNumber().equals("601575")).findFirst().orElseThrow();
        var coverItem = storeOrder.getItems().stream().filter(item -> item.getItemNumber().equals("600948")).findFirst().orElseThrow();

        OrderAcceptedEvent event = OrderAcceptedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .requisitionNumber(100000)
            .orderLines(List.of(OrderAcceptedEvent.AcceptedOrderLine.builder()
                    .reference(iPhoneItem.getReference())
                    .deliveryDate(LocalDate.of(2025, 4, 1))
                    .requisitionLineNumber(1)
                    .build(),
                OrderAcceptedEvent.AcceptedOrderLine.builder()
                    .reference(coverItem.getReference())
                    .deliveryDate(LocalDate.of(2025, 4, 1))
                    .requisitionLineNumber(2)
                    .build()))
            .build();

        kafkaTemplate.send("shipment", event);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(storeOrderRepository.findStoreOrderByReference(storeOrder.getReference()).getRequisitionNumber()).isNotNull());

        var storeOrderUpdated = storeOrderRepository.findAll().get(0);
        iPhoneItem = storeOrderUpdated.getItems().stream().filter(item -> item.getItemNumber().equals("601575")).findFirst().orElseThrow();

        assertThat(storeOrderUpdated.getRequisitionNumber()).isEqualTo(100000);
        assertThat(iPhoneItem.getExpectedDeliveryDate()).isEqualTo(LocalDate.of(2025, 4, 1));
        assertThat(storeOrderUpdated.getUpdatedAt()).isAfter(storeOrderUpdated.getCreatedAt());
        assertThat(iPhoneItem.getUpdatedAt()).isAfter(iPhoneItem.getCreatedAt());

        kafkaTemplate.send("shipment", OrderShippedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .shippingDate(LocalDate.now())
            .allItemsShipped(Boolean.FALSE)
            .orderLines(List.of(OrderShippedEvent.ShippedOrderLine.builder()
                    .reference(iPhoneItem.getReference())
                    .quantity(3)
                    .quantityNotDelivered(2)
                    .build(),
                OrderShippedEvent.ShippedOrderLine.builder()
                    .reference(coverItem.getReference())
                    .quantity(4)
                    .quantityNotDelivered(6)
                    .build()))
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("356133316249704")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("356133319119284")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("355018173728646")
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .trackAndTrace("357059830033445701")
            .quantity(3)
            .shippedDate(LocalDate.of(2023, 4, 1))
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(coverItem.getReference())
            .trackAndTrace("357059830033445701")
            .quantity(4)
            .shippedDate(LocalDate.of(2023, 4, 1))
            .build());

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("357059830033445701")).isNotNull());

        var shipment = shipmentRepository.findShipmentByTrackingNumber("357059830033445701");
        assertThat(shipment).isNotNull();
        assertThat(shipment.getId()).isNotNull();
        assertThat(shipment.getStoreId()).isEqualTo(7859);
        assertThat(shipment.getUpdatedAt()).isNotNull();
        assertThat(shipment.getCreatedAt()).isNotNull();
        assertThat(shipment.getTrackingNumber()).isEqualTo("357059830033445701");
        assertThat(shipment.getType()).isEqualTo(ShipmentType.FROM_WAREHOUSE);
        assertThat(shipment.getShippedDate()).isEqualTo(LocalDate.of(2023, 4, 1));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("357059830033445701").getStoreOrderItemShipments().get(0).getQuantity()).isNotNull());

        var shipmentItems = shipmentRepository.findShipmentByTrackingNumber("357059830033445701").getStoreOrderItemShipments();

        assertThat(shipmentItems).hasSize(2);

        StoreOrderItemShipment storeOrderItemShipment = shipmentItems.stream().filter(item -> item.getStoreOrderItem().getItemNumber().equals("601575")).findFirst().orElseThrow();
        assertThat(storeOrderItemShipment.getStoreOrderItem().getItemNumber()).isEqualTo("601575");
        assertThat(storeOrderItemShipment.getQuantity()).isEqualTo(3);
        assertThat(storeOrderItemShipment.getSerialNumbers()).hasSize(3);
        assertThat(storeOrderItemShipment.getSerialNumbers()).containsExactlyInAnyOrder(List.of("356133316249704", "356133319119284", "355018173728646").toArray(new String[3]));

        assertThat(storeOrderItemShipment.getStoreOrderItem().getQuantityShipped()).isEqualTo(3);

        var storeShipmentEntity = template.getForEntity("/v1/shipment/store/357059830033445701", StoreShipment.class);
        var storeShipment = storeShipmentEntity.getBody();
        assertThat(storeShipment).isNotNull();

        assertThat(storeShipment.getTrackingNumber()).isEqualTo("357059830033445701");
        assertThat(storeShipment.getItems()).hasSize(2);
        assertThat(storeShipment.getItems().get(0).getExpectedSerialDetails()).hasSize(3);

        //receive post nord service event
        ShipmentUpdatedEvent shipmentUpdatedEvent = new ShipmentUpdatedEvent();
        shipmentUpdatedEvent.setTrackingNumber("357059830033445701");
        shipmentUpdatedEvent.setLastUpdatedStatus(String.valueOf(StoreShipmentStatus.DELIVERED));
        shipmentUpdatedEvent.setDeliveryDate(LocalDate.of(2023, 12, 30).atStartOfDay());

        kafkaTemplatePostNord.send("postnord", shipmentUpdatedEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertEquals(StoreShipmentStatus.DELIVERED, shipmentRepository.findShipmentByTrackingNumber("357059830033445701").getStatus()));

        var shipmentDetails = shipmentRepository.findShipmentByTrackingNumber("357059830033445701");
        assertThat(shipmentDetails.getExpectedDeliveryDate()).isEqualTo(LocalDate.of(2023, 12, 30));

        // Now send the two last devices from the order
        kafkaTemplate.send("shipment", OrderShippedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .shippingDate(LocalDate.now())
            .allItemsShipped(Boolean.TRUE)
            .orderLines(List.of(OrderShippedEvent.ShippedOrderLine.builder()
                    .reference(iPhoneItem.getReference())
                    .quantity(5)
                    .quantityNotDelivered(0)
                    .build(),
                OrderShippedEvent.ShippedOrderLine.builder()
                    .reference(coverItem.getReference())
                    .quantity(10)
                    .quantityNotDelivered(0)
                    .build()))
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .trackAndTrace("457059830033445702")
            .quantity(2)
            .shippedDate(LocalDate.of(2023, 4, 2))
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(coverItem.getReference())
            .trackAndTrace("457059830033445702")
            .quantity(6)
            .shippedDate(LocalDate.of(2023, 4, 2))
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("354704013122295")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("351793056442689")
            .build());

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("457059830033445702")).isNotNull());

        var secondShipment = shipmentRepository.findShipmentByTrackingNumber("457059830033445702");
        assertThat(secondShipment).isNotNull();
        assertThat(secondShipment.getId()).isNotNull();
        assertThat(secondShipment.getStoreId()).isEqualTo(7859);
        assertThat(secondShipment.getUpdatedAt()).isNotNull();
        assertThat(secondShipment.getCreatedAt()).isNotNull();
        assertThat(secondShipment.getTrackingNumber()).isEqualTo("457059830033445702");
        assertThat(secondShipment.getType()).isEqualTo(ShipmentType.FROM_WAREHOUSE);
        assertThat(secondShipment.getShippedDate()).isEqualTo(LocalDate.of(2023, 4, 2));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("457059830033445702").getStoreOrderItemShipments().get(0).getQuantity()).isNotNull());

        var secondShipmentItems = shipmentRepository.findShipmentByTrackingNumber("457059830033445702").getStoreOrderItemShipments();

        assertThat(secondShipmentItems).hasSize(2);

        StoreOrderItemShipment secondStoreOrderItemShipment = secondShipmentItems.get(0);
        assertThat(secondStoreOrderItemShipment.getStoreOrderItem().getItemNumber()).isEqualTo("601575");
        assertThat(secondStoreOrderItemShipment.getQuantity()).isEqualTo(2);
        assertThat(secondStoreOrderItemShipment.getSerialNumbers()).hasSize(2);
        assertThat(secondStoreOrderItemShipment.getSerialNumbers()).containsExactlyInAnyOrder(List.of("354704013122295", "351793056442689").toArray(new String[2]));

        assertThat(secondStoreOrderItemShipment.getStoreOrderItem().getQuantityShipped()).isEqualTo(5);

        StoreOrderItemShipment coverShipmentItem = secondShipmentItems.get(1);
        assertThat(coverShipmentItem.getStoreOrderItem().getItemNumber()).isEqualTo("600948");
        assertThat(coverShipmentItem.getQuantity()).isEqualTo(6);

        assertThat(coverShipmentItem.getStoreOrderItem().getQuantityShipped()).isEqualTo(10);

        //receive post nord service event
        ShipmentUpdatedEvent secondShipmentUpdatedEvent = new ShipmentUpdatedEvent();
        secondShipmentUpdatedEvent.setTrackingNumber("457059830033445702");
        secondShipmentUpdatedEvent.setLastUpdatedStatus(String.valueOf(StoreShipmentStatus.DELIVERED));
        secondShipmentUpdatedEvent.setDeliveryDate(LocalDate.of(2023, 12, 31).atStartOfDay());

        kafkaTemplatePostNord.send("postnord", secondShipmentUpdatedEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("457059830033445702").getStatus().equals(StoreShipmentStatus.DELIVERED)));

        var secondShipmentDetails = shipmentRepository.findShipmentByTrackingNumber("457059830033445702");
        assertThat(secondShipmentDetails.getExpectedDeliveryDate()).isEqualTo(LocalDate.of(2023, 12, 31));

    }

    @Test
    @DisplayName("Update shipment after order line is rejected")
    void receiveOrderRejectedUpdateEvents() throws IOException {

        mockGetStore(7859);

        mockGetItemDetails("601575");

        var addResponse = template.exchange("/v1/basket/7859/601575?quantity=2", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(addResponse).isNotNull();
        assertThat(addResponse.getBody()).isNotNull();
        assertThat(addResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        stubFor(post(urlEqualTo("/mockIris/v1/order"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/ordersent.json"))));

        template.exchange("/v1/jobs/convert-baskets-to-orders?force=true", HttpMethod.POST, null, String.class);

        assertThat(storeOrderRepository.findAll()).hasSize(1);
        assertThat(storeOrderItemRepository.findAll()).hasSize(1);

        final var storeOrder = storeOrderRepository.findAll().get(0);
        var storeOrderItem = storeOrder.getItems().get(0);

        final var itemReference = storeOrderItem.getReference();

        var updatedBefore = storeOrder.getUpdatedAt();

        OrderRejectedEvent event = OrderRejectedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .orderLines(List.of(OrderRejectedEvent.RejectedOrderLine.builder()
                .reference(storeOrderItem.getReference())
                .error("Order line rejected")
                .build()))
            .build();

        kafkaTemplate.send("shipment", event);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(storeOrderRepository.findStoreOrderByReference(storeOrder.getReference()).getItems().get(0).getStatus()).isNotEqualTo(ShipmentItemStatus.CREATED));

        var storeOrderUpdated = storeOrderRepository.findAll().get(0);
        storeOrderItem = storeOrderUpdated.getItems().get(0);

        assertThat(storeOrderItem.getUpdatedAt()).isAfter(storeOrderItem.getCreatedAt());
        assertThat(storeOrderItem.getStatus()).isEqualTo(ShipmentItemStatus.REJECTED);
        assertThat(storeOrderItem.getError()).isEqualTo("Order line rejected");
    }

    @Test
    @DisplayName("Receive serialized items where tracking events are sent last")
    void receiveSerializedItemsWithTrackingEventLast() throws IOException {

        mockGetStore(7859);

        mockGetItemDetails("601575");

        var addResponse = template.exchange("/v1/basket/7859/601575?quantity=6", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(addResponse).isNotNull();
        assertThat(addResponse.getBody()).isNotNull();
        assertThat(addResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        stubFor(post(urlEqualTo("/mockIris/v1/order"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/ordersent.json"))));

        template.exchange("/v1/jobs/convert-baskets-to-orders?force=true", HttpMethod.POST, null, String.class);

        assertThat(storeOrderRepository.findAll()).hasSize(1);
        assertThat(storeOrderItemRepository.findAll()).hasSize(1);

        final var storeOrder = storeOrderRepository.findAll().get(0);
        var iPhoneItem = storeOrder.getItems().stream().filter(item -> item.getItemNumber().equals("601575")).findFirst().orElseThrow();

        OrderAcceptedEvent event = OrderAcceptedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .requisitionNumber(100001)
            .orderLines(List.of(OrderAcceptedEvent.AcceptedOrderLine.builder()
                    .reference(iPhoneItem.getReference())
                    .deliveryDate(LocalDate.of(2025, 4, 1))
                    .requisitionLineNumber(1)
                    .build()))
            .build();

        kafkaTemplate.send("shipment", event);

        await().atMost(10, SECONDS).untilAsserted(() ->
            assertThat(storeOrderRepository.findStoreOrderByReference(storeOrder.getReference()).getRequisitionNumber()).isNotNull());

        var storeOrderUpdated = storeOrderRepository.findAll().get(0);
        iPhoneItem = storeOrderUpdated.getItems().stream().filter(item -> item.getItemNumber().equals("601575")).findFirst().orElseThrow();

        assertThat(storeOrderUpdated.getRequisitionNumber()).isEqualTo(100001);
        assertThat(iPhoneItem.getExpectedDeliveryDate()).isEqualTo(LocalDate.of(2025, 4, 1));
        assertThat(storeOrderUpdated.getUpdatedAt()).isAfter(storeOrderUpdated.getCreatedAt());
        assertThat(iPhoneItem.getUpdatedAt()).isAfter(iPhoneItem.getCreatedAt());

        kafkaTemplate.send("shipment", OrderShippedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .shippingDate(LocalDate.now())
            .allItemsShipped(Boolean.FALSE)
            .orderLines(List.of(OrderShippedEvent.ShippedOrderLine.builder()
                    .reference(iPhoneItem.getReference())
                    .quantity(6)
                    .quantityNotDelivered(0)
                    .build()))
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("356133316249704")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("356133319119284")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("355018173728646")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("355281059012069")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("354819024088994")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .serialNumber("520340693567100")
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .trackAndTrace("357059830033445701")
            .quantity(2)
            .shippedDate(LocalDate.of(2023, 4, 1))
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .trackAndTrace("457059830033445701")
            .quantity(3)
            .shippedDate(LocalDate.of(2023, 4, 1))
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER.name())
            .shipmentTrackingId(storeOrder.getReference())
            .reference(iPhoneItem.getReference())
            .trackAndTrace("557059830033445701")
            .quantity(1)
            .shippedDate(LocalDate.of(2023, 4, 1))
            .build());

        await().atMost(10, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("357059830033445701")).isNotNull());

        await().atMost(10, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("457059830033445701")).isNotNull());

        await().atMost(10, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("457059830033445701").getStoreOrderItemShipments().get(0).getQuantity()).isNotNull());

        await().atMost(10, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("557059830033445701").getStoreOrderItemShipments().get(0).getQuantity()).isNotNull());

        var shipment = shipmentRepository.findShipmentByTrackingNumber("357059830033445701");
        assertThat(shipment).isNotNull();
        assertThat(shipment.getId()).isNotNull();
        assertThat(shipment.getStoreId()).isEqualTo(7859);
        assertThat(shipment.getUpdatedAt()).isNotNull();
        assertThat(shipment.getCreatedAt()).isNotNull();
        assertThat(shipment.getTrackingNumber()).isEqualTo("357059830033445701");
        assertThat(shipment.getType()).isEqualTo(ShipmentType.FROM_WAREHOUSE);
        assertThat(shipment.getShippedDate()).isEqualTo(LocalDate.of(2023, 4, 1));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentRepository.findShipmentByTrackingNumber("357059830033445701").getStoreOrderItemShipments().get(0).getQuantity()).isNotNull());

        var shipmentItems = shipmentRepository.findShipmentByTrackingNumber("357059830033445701").getStoreOrderItemShipments();

        assertThat(shipmentItems).hasSize(1);

        StoreOrderItemShipment storeOrderItemShipment = shipmentItems.stream().filter(item -> item.getStoreOrderItem().getItemNumber().equals("601575")).findFirst().orElseThrow();
        assertThat(storeOrderItemShipment.getStoreOrderItem().getItemNumber()).isEqualTo("601575");
        assertThat(storeOrderItemShipment.getQuantity()).isEqualTo(2);
        assertThat(storeOrderItemShipment.getStoreOrderItem().getQuantityShipped()).isEqualTo(6);
        assertThat(storeOrderItemShipment.getSerialNumbers()).hasSize(2);
        assertThat(storeOrderItemShipment.getSerialNumbers()).containsExactlyInAnyOrder(List.of("356133316249704", "356133319119284").toArray(new String[2]));

        var secondShipment = shipmentRepository.findShipmentByTrackingNumber("457059830033445701");
        assertThat(secondShipment).isNotNull();
        assertThat(secondShipment.getId()).isNotNull();
        assertThat(secondShipment.getStoreId()).isEqualTo(7859);
        assertThat(secondShipment.getUpdatedAt()).isNotNull();
        assertThat(secondShipment.getCreatedAt()).isNotNull();
        assertThat(secondShipment.getTrackingNumber()).isEqualTo("457059830033445701");
        assertThat(secondShipment.getType()).isEqualTo(ShipmentType.FROM_WAREHOUSE);
        assertThat(secondShipment.getShippedDate()).isEqualTo(LocalDate.of(2023, 4, 1));

        var secondShipmentItems = shipmentRepository.findShipmentByTrackingNumber("457059830033445701").getStoreOrderItemShipments();

        assertThat(secondShipmentItems).hasSize(1);

        StoreOrderItemShipment secondStoreOrderItemShipment = secondShipmentItems.get(0);
        assertThat(secondStoreOrderItemShipment.getStoreOrderItem().getItemNumber()).isEqualTo("601575");
        assertThat(secondStoreOrderItemShipment.getQuantity()).isEqualTo(3);
        assertThat(secondStoreOrderItemShipment.getSerialNumbers()).hasSize(3);
        assertThat(secondStoreOrderItemShipment.getSerialNumbers()).containsExactlyInAnyOrder(List.of("354819024088994", "355281059012069", "355018173728646").toArray(new String[3]));
        assertThat(secondStoreOrderItemShipment.getStoreOrderItem().getQuantityShipped()).isEqualTo(6);

        var thirdShipmentItems = shipmentRepository.findShipmentByTrackingNumber("557059830033445701").getStoreOrderItemShipments();

        assertThat(thirdShipmentItems).hasSize(1);

        StoreOrderItemShipment thirdStoreOrderItemShipment = thirdShipmentItems.get(0);
        assertThat(thirdStoreOrderItemShipment.getStoreOrderItem().getItemNumber()).isEqualTo("601575");
        assertThat(thirdStoreOrderItemShipment.getQuantity()).isEqualTo(1);
        assertThat(thirdStoreOrderItemShipment.getSerialNumbers()).hasSize(1);
        assertThat(thirdStoreOrderItemShipment.getSerialNumbers()).containsExactlyInAnyOrder(List.of("520340693567100").toArray(new String[1]));
        assertThat(thirdStoreOrderItemShipment.getStoreOrderItem().getQuantityShipped()).isEqualTo(6);

    }

}
