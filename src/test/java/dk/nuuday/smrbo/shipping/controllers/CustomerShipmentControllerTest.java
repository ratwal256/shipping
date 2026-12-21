package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.BaseTest;
import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.entities.CustomerShipmentItem;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentRequest;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentsResponse;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryMethod;
import dk.nuuday.smrbo.shipping.model.shipment.customer.StorePickupItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.StorePickupShipment;
import dk.nuuday.smrbo.shipping.repositories.CustomerShipmentItemRepository;
import dk.nuuday.smrbo.shipping.repositories.CustomerShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class CustomerShipmentControllerTest extends BaseTest {

    @Autowired
    private TestRestTemplate template;

    @Autowired
    private CustomerShipmentItemRepository customerShipmentItemRepository;

    @Autowired
    private CustomerShipmentRepository customerShipmentRepository;

    @BeforeEach
    void cleanup() {
        customerShipmentItemRepository.deleteAll();
        customerShipmentRepository.deleteAll();
    }

    @Test
    @DisplayName("Create a new shipment")
    void createNewShipment() throws IOException {

        stubFor(post(urlEqualTo("/mockIris/v1/order"))
            .withRequestBody(containing(LocalDate.now().toString()))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/createorder.json"))));

        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");

        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Shipment Created");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        final var findById = customerShipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94");
        assertThat(findById).isPresent();
        CustomerShipmentItem customerShipmentItem = findById.get();
        assertThat(customerShipmentItem.getCreatedAt()).isNotNull();
        assertThat(customerShipmentItem.getStatus()).isEqualTo(ShipmentItemStatus.CREATED);
        assertThat(customerShipmentItem.getCustomerShipment()).isNotNull();
        assertThat(customerShipmentItem.getCustomerShipment().getShipmentReference()).isEqualTo("5371a888-21e2-4ba7-93b5-cff40be694c3");
    }

    @Test
    @DisplayName("Create a new shipment for click and collect")
    void createNewClickAndCollect() throws IOException {

        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99", "reservation-click-collect");

        stubFor(post(urlEqualTo("/mockFrontendNotifierService/send-to-store"))
            .withRequestBody(containing("payload"))
            .withRequestBody(containing("update"))
            .withRequestBody(containing("storeId"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("OK")));

        final CustomerShipmentRequest customerShipmentRequest = buildClickAndCollectRequest();

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Shipment Created");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        final var findById = customerShipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94");
        assertThat(findById).isPresent();
        CustomerShipmentItem customerShipmentItem = findById.get();
        assertThat(customerShipmentItem.getCreatedAt()).isNotNull();
        assertThat(customerShipmentItem.getStatus()).isEqualTo(ShipmentItemStatus.CREATED);
        assertThat(customerShipmentItem.getCustomerShipment()).isNotNull();
        assertThat(customerShipmentItem.getCustomerShipment().getShipmentReference()).isEqualTo("5371a888-21e2-4ba7-93b5-cff40be694c3");
        assertThat(customerShipmentItem.getCustomerShipment().getQuoteNumber()).isEqualTo("123456");

        assertThat(customerShipmentItem.getCustomerShipment().getStoreId()).isEqualTo(1);

        var getResponse = template.exchange("/v1/shipment/customer/5371a888-21e2-4ba7-93b5-cff40be694c3", HttpMethod.GET, request, CustomerShipmentsResponse.class);
        assertThat(getResponse).isNotNull();
        assertThat(getResponse.getBody()).isNotNull();
        assertThat(getResponse.getBody().getMessage()).isEqualTo("Success");
        assertThat(getResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        assertThat(getResponse.getBody().getStorePickupShipments()).hasSize(1);

        StorePickupShipment storePickupShipment = getResponse.getBody().getStorePickupShipments().get(0);
        assertThat(storePickupShipment.getRootReference()).isEqualTo("4b878638-ac24-4cc1-a9b3-f3cf22345b99");
        assertThat(storePickupShipment.getItems()).hasSize(1);
        assertThat(storePickupShipment.getShipmentReference()).isEqualTo("5371a888-21e2-4ba7-93b5-cff40be694c3");
        var item = storePickupShipment.getItems().get(0);
        assertThat(item.getItemNumber()).isEqualTo("601575");
        assertThat(item.getStatus()).isEqualTo(ShipmentItemStatus.CREATED);
        assertThat(item.getReference()).isEqualTo("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94");
        assertThat(item.getQuantity()).isEqualTo(1);

        assertThat(storePickupShipment.getStoreId()).isEqualTo(1);
        assertThat(storePickupShipment.getCustomerName()).isEqualTo("Customer Name");
        assertThat(storePickupShipment.getCustomerEmail()).isEqualTo("test@tdc.dk");
        assertThat(storePickupShipment.getCustomerMobileNumber()).isEqualTo("22222222");
    }

    @Test
    @DisplayName("Create a new shipment for click and collect with different storeId ")
    void createNewClickAndCollectWrongStoreId() throws IOException {

        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99", "reservation-click-collect");

        final CustomerShipmentRequest customerShipmentRequest = buildClickAndCollectDifferentStoreRequest();

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Reservation store ID does not match requested store ID");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        final var findById = customerShipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94");
        assertThat(findById).isEmpty();
    }

    @Test
    @DisplayName("Create a new shipment for click and collect with warehouseId")
    void createNewClickAndCollectProvideWarehouseId() throws IOException {

        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99", "reservation-click-collect");

        final CustomerShipmentRequest customerShipmentRequest = buildClickAndCollectDifferentStoreRequest();
        customerShipmentRequest.setWarehouseId(1);
        customerShipmentRequest.setStoreId(null);

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("validDeliveryMethodForStore: For STORE_PICKUP storeId must be set and warehouseId must be null");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        final var findById = customerShipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94");
        assertThat(findById).isEmpty();
    }

    @Test
    @DisplayName("Create a new shipment with storeId but different shipment type.")
    void createNewShipmentFromStoreWithWrongDeliveryMethod() throws IOException {
        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");

        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequestFromStoreWrongDeliveryMethod();

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("validDeliveryMethodForStore: For STORE_PICKUP storeId must be set and warehouseId must be null");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
    }

    @Test
    @DisplayName("Cancel a shipment for click and collect")
    void cancelClickAndCollect() throws IOException {

        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99", "reservation-click-collect");


        final CustomerShipmentRequest customerShipmentRequest = buildClickAndCollectRequest();

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var createResponse = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(createResponse).isNotNull();
        assertThat(createResponse.getBody()).isNotNull();
        assertThat(createResponse.getBody().getMessage()).isEqualTo("Shipment Created");
        assertThat(createResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var cancelResponse = template.exchange("/v1/shipment/customer?shipmentTrackingId=5371a888-21e2-4ba7-93b5-cff40be694c3", HttpMethod.DELETE, request, CustomerShipmentResponse.class);
        assertThat(cancelResponse).isNotNull();
        assertThat(cancelResponse.getBody()).isNotNull();
        assertThat(cancelResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var findbyId = customerShipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94");
        assertThat(findbyId).isPresent();
        CustomerShipmentItem customerShipmentItem = findbyId.get();
        assertThat(customerShipmentItem.getCreatedAt()).isNotNull();
        assertThat(customerShipmentItem.getStatus()).isEqualTo(ShipmentItemStatus.CANCELLED);

        assertThat(customerShipmentItem.getCustomerShipment().getCancelledAt()).isNotNull();
    }

    @Test
    @DisplayName("Create a new shipment and cancel again")
    void createNewShipmentAndCancel() throws IOException {

        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");
        mockDeleteIrisOrder("5371a888-21e2-4ba7-93b5-cff40be694c3");

        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        final var findById = customerShipmentItemRepository.findById("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94");
        assertThat(findById).isPresent();
        CustomerShipmentItem customerShipmentItem = findById.get();

        customerShipmentItem.setStatus(ShipmentItemStatus.RELEASED);
        customerShipmentItemRepository.save(customerShipmentItem);

        var cancelResponse = template.exchange("/v1/shipment/customer?shipmentTrackingId=5371a888-21e2-4ba7-93b5-cff40be694c3", HttpMethod.DELETE, request, CustomerShipmentResponse.class);
        assertThat(cancelResponse.getBody()).isNotNull();
        assertThat(cancelResponse.getBody().getMessage()).isEqualTo("Shipment has reference c0fe39b4-93ee-41c9-996b-ef87a8f5aa94 in status RELEASED that cannot be cancelled");
        assertThat(cancelResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        customerShipmentItem.setStatus(ShipmentItemStatus.ACCEPTED);
        customerShipmentItemRepository.save(customerShipmentItem);

        cancelResponse = template.exchange("/v1/shipment/customer?shipmentTrackingId=5371a888-21e2-4ba7-93b5-cff40be694c3", HttpMethod.DELETE, request, CustomerShipmentResponse.class);
        assertThat(cancelResponse.getBody()).isNotNull();
        assertThat(cancelResponse.getBody().getMessage()).isEqualTo("Shipment cancelled");
        assertThat(cancelResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);
    }

    @Test
    @DisplayName("Create a new shipment with HOME_DELIVERY_FLEX requires instructions")
    void createNewShipmentWithHomeFlexRequiresInstructions() throws IOException {

        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");

        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();

        customerShipmentRequest.setDeliveryMethod(DeliveryMethod.HOME_DELIVERY_FLEX);
        customerShipmentRequest.getDeliveryDetails().setDeliveryInstructions(null);

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("deliveryInstructions: HOME_DELIVERY_FLEX requires deliveryDetails.deliveryInstructions to be set");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
    }

    @Test
    @DisplayName("Create a new shipment without reservation")
    void createNewShipmentWithMissingReservation() throws IOException {

        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99");

        final CustomerShipmentRequest customerShipmentRequest = buildShipmentRequest();

        customerShipmentRequest.setDeliveryItems(List.of(
            DeliveryItem.builder()
                .reference("d1fe39b4-93ee-41c9-996b-ef87a8f5aa94")
                .itemNumber("611575")
                .build()));

        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);

        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getMessage()).isEqualTo("Reservation did not contain reference d1fe39b4-93ee-41c9-996b-ef87a8f5aa94 with itemNumber 611575");
    }


    @Test
    @DisplayName("Test getCustomerShipmentItems against a storeId ")
    void testGetCustomerShipmentItems() throws IOException {

        mockIrisOrder();
        mockReservation("4b878638-ac24-4cc1-a9b3-f3cf22345b99", "reservation-click-collect");
        mockAnyFrontendNotification();

        final CustomerShipmentRequest customerShipmentRequest = buildClickAndCollectRequest();
        HttpEntity<CustomerShipmentRequest> request = new HttpEntity<>(customerShipmentRequest);
        var response = template.exchange("/v1/shipment/customer", HttpMethod.POST, request, CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Shipment Created");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var shipment = customerShipmentRepository.findCustomerShipmentByShipmentReference("5371a888-21e2-4ba7-93b5-cff40be694c3");
        var newItem = CustomerShipmentItem.builder()
            .customerShipment(shipment)
            .itemNumber("123456")
            .quantity(1)
            .status(ShipmentItemStatus.COLLECTED_IN_STORE)
            .reference(UUID.randomUUID().toString())
            .build();
        customerShipmentItemRepository.save(newItem);

        // Create a shipment and mark with new status
        mockReservation("c0bd339b-385f-448a-ac14-7a5942ce5a12", "reservation-click-collect-2");
        customerShipmentRequest.setShipmentTrackingId("1ead017f-7368-4d2a-a12f-6038f0e02e77");
        customerShipmentRequest.setRootReference("c0bd339b-385f-448a-ac14-7a5942ce5a12");
        customerShipmentRequest.getDeliveryItems().get(0).setReference("e8725d6a-f8f7-45d2-a72e-b9213a25c456");
        response = template.exchange("/v1/shipment/customer", HttpMethod.POST, new HttpEntity<>(customerShipmentRequest), CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Shipment Created");

        var item = customerShipmentItemRepository.findById("e8725d6a-f8f7-45d2-a72e-b9213a25c456");
        assertThat(item).isPresent();
        item.get().setStatus(ShipmentItemStatus.COLLECTED_IN_STORE);
        customerShipmentItemRepository.save(item.get());

        // Create a shipment for a different store
        mockReservation("15aba492-aaf5-4956-aa48-2273dc718d77", "reservation-click-collect-3");
        customerShipmentRequest.setShipmentTrackingId("1077f4ba-45ad-404f-aa77-b8af57aae2bc");
        customerShipmentRequest.setRootReference("15aba492-aaf5-4956-aa48-2273dc718d77");
        customerShipmentRequest.setStoreId(2);
        response = template.exchange("/v1/shipment/customer", HttpMethod.POST, new HttpEntity<>(customerShipmentRequest), CustomerShipmentResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Shipment Created");

        var shipmentResponseEntity = template.exchange("/v1/shipment/customer?storeId=1&status=CREATED&page=0&size=10", HttpMethod.GET, request, CustomerShipmentsResponse.class);
        assertThat(shipmentResponseEntity).isNotNull();
        CustomerShipmentsResponse shipmentsResponse = shipmentResponseEntity.getBody();
        assertThat(shipmentsResponse).isNotNull();
        assertThat(shipmentsResponse.getMessage()).isEqualTo("Success");
        assertThat(shipmentsResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(shipmentsResponse.getStorePickupShipments()).hasSize(1);
        assertThat(shipmentsResponse.getPageNumber()).isZero();
        assertThat(shipmentsResponse.getTotalNumberOfItems()).isEqualTo(1);
        assertThat(shipmentsResponse.getTotalNumberOfPages()).isEqualTo(1);
        assertThat(shipmentsResponse.getPageSize()).isEqualTo(10);
        StorePickupShipment storePickupShipment = shipmentsResponse.getStorePickupShipments().get(0);

        assertThat(storePickupShipment.getRootReference()).isEqualTo("4b878638-ac24-4cc1-a9b3-f3cf22345b99");
        assertThat(storePickupShipment.getItems()).hasSize(2);
        assertThat(storePickupShipment.getShipmentReference()).isEqualTo("5371a888-21e2-4ba7-93b5-cff40be694c3");

        StorePickupItem storePickupItem = storePickupShipment.getItems().get(0);
        assertThat(storePickupItem.getItemNumber()).isEqualTo("601575");
        assertThat(storePickupItem.getStatus()).isEqualTo(ShipmentItemStatus.CREATED);
        assertThat(storePickupItem.getReference()).isEqualTo("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94");
        assertThat(storePickupItem.getQuantity()).isEqualTo(1);
    }
}
