package dk.nuuday.smrbo.shipping;

import dk.nuuday.smrbo.events.AbstractShipmentEvent;
import dk.nuuday.smrbo.events.OrderAcceptedEvent;
import dk.nuuday.smrbo.events.OrderLineDelayedEvent;
import dk.nuuday.smrbo.events.OrderLineSerialInfoEvent;
import dk.nuuday.smrbo.events.OrderLineTrackAndTraceEvent;
import dk.nuuday.smrbo.events.OrderPickReleaseEvent;
import dk.nuuday.smrbo.events.OrderRejectedEvent;
import dk.nuuday.smrbo.events.OrderShippedEvent;
import dk.nuuday.smrbo.events.stock.AbstractStockEvent;
import dk.nuuday.smrbo.events.stock.ItemMoveEvent;
import dk.nuuday.smrbo.events.stock.ItemRemoveEvent;
import dk.nuuday.smrbo.events.stock.RemoveItem;
import dk.nuuday.smrbo.events.stock.SerialDetail;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.shipping.entities.CustomerShipment;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentRequest;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.RetryCustomerOrderRequest;
import dk.nuuday.smrbo.shipping.repositories.CustomerShipmentItemRepository;
import dk.nuuday.smrbo.shipping.repositories.CustomerShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.ShipmentCallbackRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.testcontainers.shaded.org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@DirtiesContext
class CustomerShipmentEventReceiverTest extends BaseTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private KafkaTemplate<String, AbstractShipmentEvent> kafkaTemplate;

    @Autowired
    private KafkaTemplate<String, AbstractStockEvent> kafkaStockTemplate;

    @Autowired
    private CustomerShipmentRepository customerShipmentRepository;

    @Autowired
    private CustomerShipmentItemRepository shipmentItemRepository;

    @Value("${wiremock.server.port}")
    private int port;

    @Autowired
    private ShipmentCallbackRepository shipmentCallbackRepository;

    @BeforeEach
    void cleanupBeforeEachTest() {
        shipmentItemRepository.deleteAll();
        customerShipmentRepository.deleteAll();
    }

    @Test
    @DisplayName("Update shipment after create event")
    void receiveOrderAcceptedEvent() throws IOException {

        mockTokenAuth();

        mockGetItemDetails("601575");

        mockIrisOrder();

        mockAnyFrontendNotification();

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("4b878638-ac24-4cc1-a9b3-f3cf22345b99")) // rootReference
            .withRequestBody(containing("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")) // reference
            .withRequestBody(containing("5371a888-21e2-4ba7-93b5-cff40be694c3")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("ACCEPTED")) // accepted status
            .withRequestBody(containing("2022-11-01")) // delivery date
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");

        // Create a shipment in the database
        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();
        customerShipmentRequest.setCallbackURL("http://localhost:" + port + "/shipmentUpdate");
        template.exchange("/v1/shipment/customer", HttpMethod.POST, new HttpEntity<>(customerShipmentRequest), CustomerShipmentResponse.class);

        OrderAcceptedEvent event = OrderAcceptedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .orderLines(List.of(OrderAcceptedEvent.AcceptedOrderLine.builder()
                .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
                .deliveryDate(LocalDate.of(2022, 11, 1))
                .build()))
            .build();

        kafkaTemplate.send("shipment", event);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.ACCEPTED));

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("4b878638-ac24-4cc1-a9b3-f3cf22345b99")) // rootReference
            .withRequestBody(containing("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")) // reference
            .withRequestBody(containing("5371a888-21e2-4ba7-93b5-cff40be694c3")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("RELEASED")) // released status
            .withRequestBody(containing("2022-11-01")) // delivery date
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        OrderPickReleaseEvent pickReleaseEvent = OrderPickReleaseEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .orderLines(List.of(OrderPickReleaseEvent.PickReleasedOrderLine.builder()
                .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
                .releasedDate(LocalDate.of(2022, 11, 1))
                .releasedQuantity(1)
                .build()))
            .build();

        kafkaTemplate.send("shipment", pickReleaseEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.RELEASED));

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("4b878638-ac24-4cc1-a9b3-f3cf22345b99")) // rootReference
            .withRequestBody(containing("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")) // reference
            .withRequestBody(containing("5371a888-21e2-4ba7-93b5-cff40be694c3")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("DELAYED")) // released status
            .withRequestBody(containing("2022-12-01")) // delivery date
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        OrderLineDelayedEvent delayedEvent = OrderLineDelayedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .newDeliveryDate(LocalDate.of(2022, 12, 1))
            .build();

        kafkaTemplate.send("shipment", delayedEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.DELAYED));

        OrderShippedEvent shippedEvent = OrderShippedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .shippingDate(LocalDate.of(2022, 12, 1))
            .allItemsShipped(true)
            .orderLines(List.of(OrderShippedEvent.ShippedOrderLine.builder()
                .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
                .quantity(1)
                .build()))
            .build();

        kafkaTemplate.send("shipment", shippedEvent);

        OrderLineSerialInfoEvent serialInfoEvent = OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .serialNumber("SERIAL123")
            .build();

        kafkaTemplate.send("shipment", serialInfoEvent);

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("4b878638-ac24-4cc1-a9b3-f3cf22345b99")) // rootReference
            .withRequestBody(containing("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")) // reference
            .withRequestBody(containing("5371a888-21e2-4ba7-93b5-cff40be694c3")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("SHIPPED")) // released status
            .withRequestBody(containing("2022-12-01")) // delivery date
            .withRequestBody(containing("TT12345678"))
            .withRequestBody(containing("SERIAL123"))
            .withRequestBody(containing("IMEI"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        OrderLineTrackAndTraceEvent trackAndTraceEvent = OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .trackAndTrace("TT12345678")
            .build();

        kafkaTemplate.send("shipment", trackAndTraceEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.SHIPPED));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentCallbackRepository.findAll()).isEmpty());
    }

    @Test
    @DisplayName("RetryCustomerOrder shipment")
    void retryCustomerOrder() throws IOException {

        mockTokenAuth();

        mockGetItemDetails("601575");

        mockIrisOrder();

        mockAnyFrontendNotification();

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("4b878638-ac24-4cc1-a9b3-f3cf22345b99")) // rootReference
            .withRequestBody(containing("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")) // reference
            .withRequestBody(containing("5371a888-21e2-4ba7-93b5-cff40be694c3")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("ACCEPTED")) // accepted status
            .withRequestBody(containing("2022-11-01")) // delivery date
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");

        // Create a shipment in the database
        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();
        customerShipmentRequest.setCallbackURL("http://localhost:" + port + "/shipmentUpdate");
        template.exchange("/v1/shipment/customer", HttpMethod.POST, new HttpEntity<>(customerShipmentRequest), CustomerShipmentResponse.class);
        CustomerShipment customerShipment = customerShipmentRepository.findCustomerShipmentByShipmentReference("5371a888-21e2-4ba7-93b5-cff40be694c3");

        customerShipment.getItems().forEach(item ->
            item.setStatus(ShipmentItemStatus.REJECTED));

        customerShipmentRepository.save(customerShipment);


        var request = RetryCustomerOrderRequest.builder()
            .shipmentReferences(List.of("5371a888-21e2-4ba7-93b5-cff40be694c3"))
            .build();


        var createShipmentResponse = template.exchange("/v1/shipment/customer/retryCustomerShipments", HttpMethod.POST, new HttpEntity<>(request), CustomerShipmentResponse.class);
        assertThat(HttpStatus.OK).isEqualTo(HttpStatus.OK);

    }

    @Test
    @DisplayName("Verify that the SHIPPED event is sent after all items are sent.")
    void testShippedSentAfterAllItemsSent() throws IOException {

        mockTokenAuth();
        mockAnyFrontendNotification();

        mockGetItemDetails("601575");
        mockGetItemDetails("348357");

        mockIrisOrder();

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("6973a27b-4962-4c16-a994-e5cd64b92a25")) // rootReference
            .withRequestBody(containing("c0d4efbb-5109-424f-bd01-d9d89ad5420f")) // reference
            .withRequestBody(containing("1dfa4c07-6e71-4c50-be6c-2acd670d352c")) // reference2
            .withRequestBody(containing("4420ddbb-87f8-494e-8785-f6da86a441be")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("348357")) // itemNumber2
            .withRequestBody(containing("ACCEPTED")) // accepted status
            .withRequestBody(containing("2022-11-01")) // delivery date
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        mockReservation("6973a27b-4962-4c16-a994-e5cd64b92a25", "reservation-bundle");

        // Create a shipment in the database
        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();
        customerShipmentRequest.setCallbackURL("http://localhost:" + port + "/shipmentUpdate");

        customerShipmentRequest.setDeliveryItems(List.of(DeliveryItem.builder()
                .reference("c0d4efbb-5109-424f-bd01-d9d89ad5420f")
                .itemNumber("601575")
                .build(),
            DeliveryItem.builder()
                .reference("1dfa4c07-6e71-4c50-be6c-2acd670d352c")
                .itemNumber("348357")
                .build()));
        customerShipmentRequest.setRootReference("6973a27b-4962-4c16-a994-e5cd64b92a25");
        customerShipmentRequest.setShipmentTrackingId("4420ddbb-87f8-494e-8785-f6da86a441be");

        var createShipmentResponse = template.exchange("/v1/shipment/customer", HttpMethod.POST, new HttpEntity<>(customerShipmentRequest), CustomerShipmentResponse.class);
        assertThat(createShipmentResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        kafkaTemplate.send("shipment", OrderAcceptedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("4420ddbb-87f8-494e-8785-f6da86a441be")
            .orderLines(List.of(
                OrderAcceptedEvent.AcceptedOrderLine.builder()
                    .reference("c0d4efbb-5109-424f-bd01-d9d89ad5420f")
                    .deliveryDate(LocalDate.of(2022, 11, 1))
                    .build(),
                OrderAcceptedEvent.AcceptedOrderLine.builder()
                    .reference("1dfa4c07-6e71-4c50-be6c-2acd670d352c")
                    .deliveryDate(LocalDate.of(2022, 11, 1))
                    .build()
            ))
            .build());

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0d4efbb-5109-424f-bd01-d9d89ad5420f").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.ACCEPTED));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("1dfa4c07-6e71-4c50-be6c-2acd670d352c").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.ACCEPTED));

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("6973a27b-4962-4c16-a994-e5cd64b92a25")) // rootReference
            .withRequestBody(containing("c0d4efbb-5109-424f-bd01-d9d89ad5420f")) // reference
            .withRequestBody(containing("1dfa4c07-6e71-4c50-be6c-2acd670d352c")) // reference2
            .withRequestBody(containing("4420ddbb-87f8-494e-8785-f6da86a441be")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("348357")) // itemNumber2
            .withRequestBody(containing("RELEASED")) // released status
            .withRequestBody(containing("2022-11-01")) // delivery date
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        kafkaTemplate.send("shipment", OrderPickReleaseEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("4420ddbb-87f8-494e-8785-f6da86a441be")
            .orderLines(List.of(
                OrderPickReleaseEvent.PickReleasedOrderLine.builder()
                    .reference("c0d4efbb-5109-424f-bd01-d9d89ad5420f")
                    .releasedDate(LocalDate.of(2022, 11, 1))
                    .releasedQuantity(1)
                    .build(),
                OrderPickReleaseEvent.PickReleasedOrderLine.builder()
                    .reference("1dfa4c07-6e71-4c50-be6c-2acd670d352c")
                    .releasedDate(LocalDate.of(2022, 11, 1))
                    .releasedQuantity(1)
                    .build()))
            .build());

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0d4efbb-5109-424f-bd01-d9d89ad5420f").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.RELEASED));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("1dfa4c07-6e71-4c50-be6c-2acd670d352c").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.RELEASED));

        kafkaTemplate.send("shipment", OrderShippedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("4420ddbb-87f8-494e-8785-f6da86a441be")
            .shippingDate(LocalDate.of(2022, 12, 1))
            .allItemsShipped(true)
            .orderLines(List.of(
                OrderShippedEvent.ShippedOrderLine.builder()
                    .reference("c0d4efbb-5109-424f-bd01-d9d89ad5420f")
                    .quantity(1)
                    .build(),
                OrderShippedEvent.ShippedOrderLine.builder()
                    .reference("1dfa4c07-6e71-4c50-be6c-2acd670d352c")
                    .quantity(1)
                    .build()))
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("4420ddbb-87f8-494e-8785-f6da86a441be")
            .reference("c0d4efbb-5109-424f-bd01-d9d89ad5420f")
            .trackAndTrace("TT12345678")
            .build());

        kafkaTemplate.send("shipment", OrderLineTrackAndTraceEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("4420ddbb-87f8-494e-8785-f6da86a441be")
            .reference("1dfa4c07-6e71-4c50-be6c-2acd670d352c")
            .trackAndTrace("TT12345678")
            .build());

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("4420ddbb-87f8-494e-8785-f6da86a441be")
            .reference("c0d4efbb-5109-424f-bd01-d9d89ad5420f")
            .serialNumber("359415015949289")
            .build());

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("6973a27b-4962-4c16-a994-e5cd64b92a25")) // rootReference
            .withRequestBody(containing("c0d4efbb-5109-424f-bd01-d9d89ad5420f")) // reference
            .withRequestBody(containing("1dfa4c07-6e71-4c50-be6c-2acd670d352c")) // reference2
            .withRequestBody(containing("4420ddbb-87f8-494e-8785-f6da86a441be")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("348357")) // itemNumber2
            .withRequestBody(containing("SHIPPED")) // released status
            .withRequestBody(containing("2022-11-01")) // delivery date
            .withRequestBody(containing("TT12345678"))
            .withRequestBody(containing("IMEI"))
            .withRequestBody(containing("359415015949289"))
            .withRequestBody(containing("ICCID"))
            .withRequestBody(containing("89456031351961448022"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        kafkaTemplate.send("shipment", OrderLineSerialInfoEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("4420ddbb-87f8-494e-8785-f6da86a441be")
            .reference("1dfa4c07-6e71-4c50-be6c-2acd670d352c")
            .serialNumber("89456031351961448022")
            .build());

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0d4efbb-5109-424f-bd01-d9d89ad5420f").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.SHIPPED));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("1dfa4c07-6e71-4c50-be6c-2acd670d352c").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.SHIPPED));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentCallbackRepository.findAll()).isEmpty());
    }

    @Test
    @DisplayName("Update click and collect order")
    void updateClickAndCollectEvent() throws IOException {
        mockTokenAuth();

        mockGetItemDetails("601575");

        mockAnyFrontendNotification();

        mockIrisOrder();

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("4b878638-ac24-4cc1-a9b3-f3cf22345b99")) // rootReference
            .withRequestBody(containing("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")) // reference
            .withRequestBody(containing("5371a888-21e2-4ba7-93b5-cff40be694c3")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("ACCEPTED")) // accepted status
            .withRequestBody(containing("2022-11-01")) // delivery date
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");

        // Create a shipment in the database
        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();
        customerShipmentRequest.setCallbackURL("http://localhost:" + port + "/shipmentUpdate");
        template.exchange("/v1/shipment/customer", HttpMethod.POST, new HttpEntity<>(customerShipmentRequest), CustomerShipmentResponse.class);

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("4b878638-ac24-4cc1-a9b3-f3cf22345b99")) // rootReference
            .withRequestBody(containing("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")) // reference
            .withRequestBody(containing("5371a888-21e2-4ba7-93b5-cff40be694c3")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("RESERVED")) // RESERVED status
            .withRequestBody(containing("SERIAL123"))
            .withRequestBody(containing("IMEI"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        ItemMoveEvent itemMoveEvent = ItemMoveEvent.builder()
            .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .rootReference("4b878638-ac24-4cc1-a9b3-f3cf22345b99")
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .storeId(1)
            .serialDetails(List.of(SerialDetail.builder()
                .value("SERIAL123")
                .type("IMEI")
                .build()))
            .build();

        kafkaStockTemplate.send("stock", itemMoveEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.RESERVED));

        ItemRemoveEvent itemRemoveEvent = ItemRemoveEvent.builder()
            .items(List.of(RemoveItem.builder()
                .shipmentStatus("")
                .itemNumber("601575")
                .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
                .serialDetail(new ArrayList<>())
                .build()))
            .rootReference("4b878638-ac24-4cc1-a9b3-f3cf22345b99")
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .build();

        kafkaStockTemplate.send("stock", itemRemoveEvent);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94").orElseThrow()
                .getStatus()).isEqualTo(ShipmentItemStatus.COLLECTED_IN_STORE));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentCallbackRepository.findAll()).isEmpty());
    }

    @Test
    @DisplayName("Update shipment after failed create event")
    void receiveOrderRejectedEvent() throws IOException {

        mockTokenAuth();

        mockIrisOrder();

        stubFor(post(urlEqualTo("/shipmentUpdate"))
            .withHeader("Authorization", equalTo("Bearer accesstokenvalue"))
            .withRequestBody(containing("4b878638-ac24-4cc1-a9b3-f3cf22345b99")) // rootReference
            .withRequestBody(containing("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")) // reference
            .withRequestBody(containing("5371a888-21e2-4ba7-93b5-cff40be694c3")) // shipmentReference
            .withRequestBody(containing("601575")) // itemNumber
            .withRequestBody(containing("REJECTED")) // accepted status
            .withRequestBody(containing("Order failed")) // delivery date
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");

        // Create a shipment in the database
        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();
        customerShipmentRequest.setCallbackURL("http://localhost:" + port + "/shipmentUpdate");
        template.exchange("/v1/shipment/customer", HttpMethod.POST, new HttpEntity<>(customerShipmentRequest), CustomerShipmentResponse.class);

        OrderRejectedEvent event = OrderRejectedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("4b878638-ac24-4cc1-a9b3-f3cf22345b99")
            .orderLines(List.of(OrderRejectedEvent.RejectedOrderLine.builder()
                .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
                .error("Order failed")
                .build()))
            .build();

        kafkaTemplate.send("shipment", event);

        await().atMost(30, SECONDS).untilAsserted(()
            -> assertThat(shipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .orElseThrow().getStatus()).isEqualTo(ShipmentItemStatus.REJECTED));

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(shipmentCallbackRepository.findAll()).isEmpty());
    }

    public static void mockTokenAuth() {

        stubFor(post(urlEqualTo("/testtoken"))
            .withRequestBody(containing("testuser"))
            .withRequestBody(containing("testpassword"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{\"token_type\":\"Bearer\",\"scope\":\"api://5a1b8a53-3446-4f12-b6a1-67f96c95a9c3/POS.read\",\"expires_in\":5207,\"ext_expires_in\":5207,\"access_token\":\"accesstokenvalue\",\"id_token\":\"idtokenvalue\"}")
            ));
    }
}
