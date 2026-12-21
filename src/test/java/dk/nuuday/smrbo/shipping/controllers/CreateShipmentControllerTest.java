package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.model.stock.UpdateSerialItemRequest;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.entities.ShipmentAddress;
import dk.nuuday.smrbo.shipping.model.shipment.address.DeliveryNote;
import dk.nuuday.smrbo.shipping.model.shipment.create.AddToCreateShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.create.Courier;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentDetails;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.create.NonSpecificItem;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipment;
import dk.nuuday.smrbo.shipping.repositories.CreateShipmentItemRepository;
import dk.nuuday.smrbo.shipping.repositories.CreateShipmentNonSpecificItemRepository;
import dk.nuuday.smrbo.shipping.repositories.CreateShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.ShipmentAddressRepository;
import dk.nuuday.smrbo.shipping.repositories.ShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.time.LocalDateTime;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static dk.nuuday.smrbo.shipping.BaseTest.getResponse;
import static dk.nuuday.smrbo.shipping.BaseTest.mockGetItemDetails;
import static dk.nuuday.smrbo.shipping.BaseTest.mockGetStore;
import static dk.nuuday.smrbo.shipping.model.ShipmentType.TO_WAREHOUSE;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class CreateShipmentControllerTest {

    @Autowired
    private TestRestTemplate template;

    @Autowired
    private CreateShipmentRepository createShipmentRepository;

    @Autowired
    private CreateShipmentItemRepository createShipmentItemRepository;

    @Autowired
    private ShipmentAddressRepository shipmentAddressRepository;
    @Autowired
    private ShipmentRepository shipmentRepository;
    @Autowired
    private CreateShipmentNonSpecificItemRepository createShipmentNonSpecificItemRepository;

    @BeforeEach
    void cleanupAfterTest() {
        createShipmentNonSpecificItemRepository.deleteAll();
        createShipmentItemRepository.deleteAll();
        createShipmentRepository.deleteAll();
    }

    @Test
    @DisplayName("Get empty shipment for creation")
    void getEmptyShipment() throws IOException {
        mockFullEmptyShipment();

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(response.getBody()).isNotNull();

        var createShipment = response.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Success");
        assertThat(createShipment.getResult()).isEqualTo(Result.SUCCESS);
        var details = createShipment.getDetails();
        assertThat(details).isNotNull();
        assertThat(details.getItems()).isNotNull();
        assertThat(details.getItems()).hasSize(15);

        assertThat(details.getStoreId()).isEqualTo(7859);
        assertThat(details.getItemsPending()).isEqualTo(15);
        assertThat(details.getItemsAdded()).isZero();
    }

    @Test
    @DisplayName("Add a serialized item to a new shipment and remove again")
    void addSerializedItemToShipmentAndRemoveAgain() throws IOException {
        mockFullEmptyShipment();

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(response.getBody()).isNotNull();
        var createShipment = response.getBody();
        var details = createShipment.getDetails();
        assertThat(details.getItems()).isNotNull();
        assertThat(details.getItems()).hasSize(15);

        assertThat(details.getItems().stream().noneMatch(item -> item.getItemNumber().equals("600282") && item.getId() != null)).isTrue();

        mockItemScan("356482100542414");
        var addResponse = template.exchange("/v1/shipment/create/7859/356482100542414", HttpMethod.PUT, null, AddToCreateShipmentResponse.class);
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        createShipment = response.getBody();
        details = createShipment.getDetails();
        assertThat(details.getItemsAdded()).isEqualTo(1);
        assertThat(details.getItems().stream().filter(item -> item.getItemNumber().equals("600282") && item.getId() != null && "356482100542414".equals(item.getSerialDetails().getValue())).count()).isEqualTo(1);

        var item = details.getItems().stream().filter(item1 -> item1.getId() != null).findFirst().orElseThrow();

        var removeResponse = template.exchange("/v1/shipment/create/7859?id=" + item.getId(), HttpMethod.DELETE, null, CreateShipmentResponse.class);
        assertThat(removeResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(removeResponse.getBody()).isNotNull();
        details = removeResponse.getBody().getDetails();
        assertThat(details.getItems().stream().noneMatch(item1 -> item1.getItemNumber().equals("600282") && item1.getId() != null)).isTrue();

        response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        createShipment = response.getBody();
        details = createShipment.getDetails();
        assertThat(details.getItems().stream().noneMatch(item1 -> item1.getItemNumber().equals("600282") && item1.getId() != null)).isTrue();
    }

    @Test
    @DisplayName("Add a non serialized item to a new shipment")
    void addNonSerializedItemToShipment() throws IOException {
        mockFullEmptyShipment();

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        var createShipment = response.getBody();
        var details = createShipment.getDetails();
        assertThat(details.getItems().stream().noneMatch(item -> item.getItemNumber().equals("349439") && item.getId() != null)).isTrue();

        mockItemScan("570724102009");
        var addResponse = template.exchange("/v1/shipment/create/7859/570724102009", HttpMethod.PUT, null, AddToCreateShipmentResponse.class);
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        createShipment = response.getBody();
        details = createShipment.getDetails();
        assertThat(details.getItemsAdded()).isEqualTo(1);
        assertThat(details.getItems().stream().filter(item -> item.getItemNumber().equals("349439") && item.getId() != null).count()).isEqualTo(1);
    }

    @DisplayName("Set recipient on shipment")
    @Test
    void setRecipientOnShipment() throws IOException {
        mockFullEmptyShipment();
        mockGetStore(7859);

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        var addResponse = template.exchange("/v1/shipment/create/7859/recipient?recipientStoreId=7859", HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(addResponse.getBody()).isNotNull();
        var createShipment = addResponse.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Recipient set on shipment");
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        var details = createShipment.getDetails();
        assertThat(details.getRecipientStoreId()).isEqualTo(7859);
        assertThat(details.getRecipientLocationId()).isNull();
        assertThat(details.getRecipientName()).isEqualTo("YouSee Lyngby");

        final var shipmentAddress = ShipmentAddress.builder()
            .address1("Test")
            .postal("1234")
            .city("City")
            .name("Test location")
            .deliveryNote(DeliveryNote.REPAIR)
            .event(UpdateSerialItemRequest.EventEnum.ITEM_SENT_TO_REPAIR_CENTER)
            .build();

        shipmentAddressRepository.save(shipmentAddress);

        addResponse = template.exchange("/v1/shipment/create/7859/recipient?recipientLocationId=" + shipmentAddress.getId(), HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(addResponse.getBody()).isNotNull();
        createShipment = addResponse.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Recipient set on shipment");
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        details = createShipment.getDetails();
        assertThat(details.getRecipientStoreId()).isNull();
        assertThat(details.getRecipientLocationId()).isEqualTo(shipmentAddress.getId());
        assertThat(details.getRecipientName()).isEqualTo("Test location");
    }

    @DisplayName("Set pickup time on shipment")
    @Test
    void setPickupTimeOnShipment() throws IOException {
        mockFullEmptyShipment();

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        var addResponse = template.exchange("/v1/shipment/create/7859/pickup-time/2024-03-03 14:00", HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(addResponse.getBody()).isNotNull();
        var createShipment = addResponse.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Pickup time set on shipment");
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        var details = createShipment.getDetails();
        assertThat(details.getPickupTime()).isEqualTo(LocalDateTime.of(2024, 3, 3, 14, 0));

        var deleteResponse = template.exchange("/v1/shipment/create/7859/pickup-time", HttpMethod.DELETE, null, CreateShipmentResponse.class);
        assertThat(deleteResponse.getBody()).isNotNull();
        createShipment = deleteResponse.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Pickup time unset on shipment");
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        details = createShipment.getDetails();
        assertThat(details.getPickupTime()).isNull();
    }

    @DisplayName("Set courier on shipment")
    @Test
    void setCourierOnShipment() throws IOException {
        mockFullEmptyShipment();

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        var addResponse = template.exchange("/v1/shipment/create/7859/courier/MANUAL?handledBy=Peter", HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(addResponse.getBody()).isNotNull();
        var createShipment = addResponse.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Courier set on shipment");
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        var details = createShipment.getDetails();
        assertThat(details.getCourier()).isEqualTo(Courier.MANUAL);
        assertThat(details.getHandledBy()).isEqualTo("Peter");
    }

    @DisplayName("Set weight on shipment")
    @Test
    void setWeightOnShipment() throws IOException {
        mockFullEmptyShipment();

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        var addResponse = template.exchange("/v1/shipment/create/7859/weight/500", HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(addResponse.getBody()).isNotNull();
        var createShipment = addResponse.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Weight set on shipment");
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        var details = createShipment.getDetails();
        assertThat(details.getWeight()).isEqualTo(500);
    }

    @Test
    @DisplayName("Get empty shipment for creation, filtered by itemGroup")
    void getEmptyShipmentFiltered() throws IOException {
        mockPendingShipmentWithItems();
        mockGetItemFromDetails(212541L);
        mockGetItemFromDetails(212562L);
        mockGetItemFromDetails(212566L);

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859?itemGroupId=AM35", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(response.getBody()).isNotNull();

        var createShipment = response.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Success");
        assertThat(createShipment.getResult()).isEqualTo(Result.SUCCESS);
        var details = createShipment.getDetails();
        assertThat(details).isNotNull();
        assertThat(details.getItems()).isNotNull();
        assertThat(details.getItems()).hasSize(3);
        assertThat(details.getItemsPending()).isEqualTo(3);
    }

    @Test
    @DisplayName("Create a full store to store transfer")
    void createStoreToStoreTransfer() throws IOException {
        mockFullEmptyShipment();
        mockGetStore(7859);
        mockGetItemDetails("600282");
        mockGetItemDetails("602772");

        stubFor(put(urlEqualTo("/mockStock/v1/management/stock-item/status/serial"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        stubFor(put(urlEqualTo("/mockStock/v1/management/stock-item/status/non-serial"))
            .withRequestBody(matchingJsonPath("$.itemNumber", equalTo("602772")))
            .withRequestBody(matchingJsonPath("$.eventKey", equalTo("SHIPMENT_ID")))
            .withRequestBody(matchingJsonPath("$.event", equalTo("ITEM_SENT_TO_STORE")))
            .withRequestBody(matchingJsonPath("$.fromStatus", equalTo("PENDING_SHIPMENT")))
            .withRequestBody(matchingJsonPath("$.toStatus", equalTo("SENT_TO_OTHER_STORE")))
            .withRequestBody(matchingJsonPath("$.itemCount", equalTo("2")))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{}")));

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859", CreateShipmentResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(response.getBody()).isNotNull();
        var createShipment = response.getBody();
        var details = createShipment.getDetails();
        assertThat(details.getItems()).isNotNull();
        assertThat(details.getItems()).hasSize(15);

        assertThat(details.getItems().stream().noneMatch(item -> item.getItemNumber().equals("600282") && item.getId() != null)).isTrue();

        mockItemScan("356482100542414");
        var addResponse = template.exchange("/v1/shipment/create/7859/356482100542414", HttpMethod.PUT, null, AddToCreateShipmentResponse.class);
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        // Add two headphones without serial
        mockItemScan("6925281974526");
        addResponse = template.exchange("/v1/shipment/create/7859/6925281974526", HttpMethod.PUT, null, AddToCreateShipmentResponse.class);
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        addResponse = template.exchange("/v1/shipment/create/7859/6925281974526", HttpMethod.PUT, null, AddToCreateShipmentResponse.class);
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        var setRecipientResponse = template.exchange("/v1/shipment/create/7859/recipient?recipientStoreId=7859", HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(setRecipientResponse.getBody()).isNotNull();
        createShipment = setRecipientResponse.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Recipient set on shipment");
        assertThat(setRecipientResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        var setCourierResponse = template.exchange("/v1/shipment/create/7859/courier/MANUAL?handledBy=Peter", HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(setCourierResponse.getBody()).isNotNull();
        var body = setCourierResponse.getBody();
        assertThat(body.getMessage()).isEqualTo("Courier set on shipment");
        assertThat(setCourierResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        var createShipmentResponse = template.exchange("/v1/shipment/create/7859", HttpMethod.POST, null, CreateShipmentResponse.class);
        assertThat(createShipmentResponse.getBody()).isNotNull();
        body = createShipmentResponse.getBody();
        assertThat(body.getMessage()).startsWith("Shipment created with trackingNumber");
        assertThat(createShipmentResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(body.getDetails().getTrackingNumber()).isNotNull();

        var createdShipment = shipmentRepository.findShipmentByTrackingNumber(body.getDetails().getTrackingNumber());
        assertThat(createdShipment).isNotNull();

        assertThat(createdShipment.getStoreTransferItems()).hasSize(2);

        var phone = createdShipment.getStoreTransferItems().stream().filter(item -> item.getItemNumber().equals("600282")).findFirst().orElseThrow();
        assertThat(phone.getQuantity()).isEqualTo(1);
        assertThat(phone.getSerialNumbers()).hasSize(1);
        assertThat(phone.getSerialNumbers()).contains("356482100542414");

        var covers = createdShipment.getStoreTransferItems().stream().filter(item -> item.getItemNumber().equals("602772")).findFirst().orElseThrow();
        assertThat(covers.getQuantity()).isEqualTo(2);
        assertThat(covers.getSerialNumbers()).isEmpty();
    }

    @Test
    @DisplayName("Add, change and remove non specific item on shipment")
    void addChangeAndRemoveNonSpecificItemOnShipment() throws IOException {

        mockGetStore(7859);

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859?type=NON_SPECIFIC_ITEMS", CreateShipmentResponse.class);
        assertThat(response.getBody()).isNotNull();
        var createShipment = response.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Success");
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        var details = createShipment.getDetails();
        assertThat(details.getItems()).isNull();
        assertThat(details.getNonSpecificItems()).isNotNull();
        assertThat(details.getNonSpecificItems()).isEmpty();

        // add non specific item via post call
        var item = NonSpecificItem.builder()
            .itemType("TV box")
            .description("Bla bla bla")
            .build();

        var addResponse = template.postForEntity("/v1/shipment/create/7859/non-specific-item", item, CreateShipmentResponse.class);
        var addBody = addResponse.getBody();
        assertThat(addBody).isNotNull();
        assertThat(addBody.getMessage()).isEqualTo("Item added to shipment");
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        var itemsAdded = addBody.getDetails().getNonSpecificItems();
        assertThat(itemsAdded).hasSize(1);
        var itemAdded = itemsAdded.get(0);
        assertThat(itemAdded.getQuantity()).isEqualTo(1);
        assertThat(itemAdded.getDescription()).isEqualTo("Bla bla bla");
        assertThat(itemAdded.getItemType()).isEqualTo("TV box");
        assertThat(itemAdded.getId()).isNotNull();

        var updateResponse = template.exchange("/v1/shipment/create/7859/non-specific-item/" + itemAdded.getId() + "?quantity=20", HttpMethod.PUT, null, CreateShipmentResponse.class);
        var updateBody = updateResponse.getBody();
        assertThat(updateBody).isNotNull();
        assertThat(updateBody.getMessage()).isEqualTo("Item quantity updated on shipment");
        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        var itemsUpdated = updateBody.getDetails().getNonSpecificItems();
        assertThat(itemsUpdated).hasSize(1);
        var itemUpdated = itemsUpdated.get(0);
        assertThat(itemUpdated.getQuantity()).isEqualTo(20);
        assertThat(itemUpdated.getDescription()).isEqualTo("Bla bla bla");
        assertThat(itemUpdated.getItemType()).isEqualTo("TV box");
        assertThat(itemUpdated.getId()).isEqualTo(itemAdded.getId());
        assertThat(updateBody.getDetails().getItemsAdded()).isEqualTo(20);

        var removeResponse = template.exchange("/v1/shipment/create/7859/non-specific-item/" + itemAdded.getId() + "?quantity=0", HttpMethod.PUT, null, CreateShipmentResponse.class);
        var removeBody = removeResponse.getBody();
        assertThat(removeBody).isNotNull();
        assertThat(removeBody.getMessage()).isEqualTo("Item quantity updated on shipment");
        assertThat(removeResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(removeBody.getDetails().getNonSpecificItems()).isEmpty();
        assertThat(removeBody.getDetails().getItems()).isNull();
        assertThat(removeBody.getDetails().getItemsAdded()).isZero();
    }

    @Test
    @DisplayName("Create a full non specific item shipment to warehouse")
    void createNonSpecificItemShipmentToWarehouse() throws IOException {

        mockGetStore(7859);

        ShipmentAddress shipmentAddress = ShipmentAddress.builder()
            .address1("Test")
            .postal("1234")
            .city("City")
            .name("Default location")
            .deliveryNote(DeliveryNote.NON_SPECIFIC)
            .event(UpdateSerialItemRequest.EventEnum.ITEM_RETURNED_TO_CENTRAL_STOCK)
            .build();
        shipmentAddressRepository.save(shipmentAddress);

        // Call the get create shipment method
        var response = template.getForEntity("/v1/shipment/create/7859?type=NON_SPECIFIC_ITEMS", CreateShipmentResponse.class);
        assertThat(response.getBody()).isNotNull();
        var createShipment = response.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Success");
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        var details = createShipment.getDetails();
        assertThat(details.getItems()).isNull();
        assertThat(details.getNonSpecificItems()).isNotNull();
        assertThat(details.getNonSpecificItems()).isEmpty();

        assertThat(details.getRecipientName()).isEqualTo("Default location");

        // add non specific item via post call
        var item = NonSpecificItem.builder()
            .itemType("TV box")
            .description("Bla bla bla")
            .build();

        var addResponse = template.postForEntity("/v1/shipment/create/7859/non-specific-item", item, CreateShipmentResponse.class);
        var addBody = addResponse.getBody();
        assertThat(addBody).isNotNull();
        assertThat(addBody.getMessage()).isEqualTo("Item added to shipment");
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        var itemsAdded = addBody.getDetails().getNonSpecificItems();
        assertThat(itemsAdded).hasSize(1);
        var itemAdded = itemsAdded.get(0);
        assertThat(itemAdded.getQuantity()).isEqualTo(1);
        assertThat(itemAdded.getDescription()).isEqualTo("Bla bla bla");
        assertThat(itemAdded.getItemType()).isEqualTo("TV box");
        assertThat(itemAdded.getId()).isNotNull();

        var updateResponse = template.exchange("/v1/shipment/create/7859/non-specific-item/" + itemAdded.getId() + "?quantity=20", HttpMethod.PUT, null, CreateShipmentResponse.class);
        var updateBody = updateResponse.getBody();
        assertThat(updateBody).isNotNull();
        assertThat(updateBody.getMessage()).isEqualTo("Item quantity updated on shipment");
        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        var itemsUpdated = updateBody.getDetails().getNonSpecificItems();
        assertThat(itemsUpdated).hasSize(1);
        var itemUpdated = itemsUpdated.get(0);
        assertThat(itemUpdated.getQuantity()).isEqualTo(20);
        assertThat(itemUpdated.getDescription()).isEqualTo("Bla bla bla");
        assertThat(itemUpdated.getItemType()).isEqualTo("TV box");
        assertThat(itemUpdated.getId()).isEqualTo(itemAdded.getId());

        ShipmentAddress shipmentAddress2 = ShipmentAddress.builder()
            .address1("Test")
            .postal("1234")
            .city("City")
            .name("Test location")
            .deliveryNote(DeliveryNote.DEFAULT)
            .event(UpdateSerialItemRequest.EventEnum.ITEM_RETURNED_TO_CENTRAL_STOCK)
            .build();
        shipmentAddressRepository.save(shipmentAddress2);

        var setRecipientResponse = template.exchange("/v1/shipment/create/7859/recipient?recipientLocationId=" + shipmentAddress2.getId(), HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(setRecipientResponse.getBody()).isNotNull();
        createShipment = setRecipientResponse.getBody();
        assertThat(createShipment.getMessage()).isEqualTo("Recipient set on shipment");
        assertThat(setRecipientResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        CreateShipmentDetails updatedDetails = setRecipientResponse.getBody().getDetails();
        assertThat(updatedDetails.getRecipientName()).isEqualTo("Test location");

        var setCourierResponse = template.exchange("/v1/shipment/create/7859/courier/POSTNORD", HttpMethod.PUT, null, CreateShipmentResponse.class);
        assertThat(setCourierResponse.getBody()).isNotNull();
        var body = setCourierResponse.getBody();
        assertThat(body.getMessage()).isEqualTo("Courier set on shipment");
        assertThat(setCourierResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        stubFor(post(urlEqualTo("/mockPostnord/v1/postnord/shipment/book"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/postnord.json"))));

        var createShipmentResponse = template.exchange("/v1/shipment/create/7859", HttpMethod.POST, null, CreateShipmentResponse.class);
        assertThat(createShipmentResponse.getBody()).isNotNull();
        body = createShipmentResponse.getBody();
        assertThat(body.getMessage()).startsWith("Shipment created with trackingNumber");
        assertThat(createShipmentResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(body.getDetails().getTrackingNumber()).isEqualTo("00373501093094511582");

        var createdShipment = shipmentRepository.findShipmentByTrackingNumber(body.getDetails().getTrackingNumber());
        assertThat(createdShipment).isNotNull();

        assertThat(createdShipment.getStoreTransferItems()).isEmpty();

        var shipmentResponse = template.getForEntity("/v1/shipment/store/00373501093094511582", StoreShipment.class);
        assertThat(shipmentResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        var shipment = shipmentResponse.getBody();
        assertThat(shipment).isNotNull();

        assertThat(shipment.getType()).isEqualTo(TO_WAREHOUSE);
        assertThat(shipment.getItems()).isEmpty();
        assertThat(shipment.getNonSpecificItems()).hasSize(1);
        assertThat(shipment.getTotalExpectedItems()).isEqualTo(20);
        assertThat(shipment.getTotalReceivedItems()).isZero();
        var nonSpecificItem = shipment.getNonSpecificItems().get(0);
        assertThat(nonSpecificItem.getItemType()).isEqualTo("TV box");
        assertThat(nonSpecificItem.getDescription()).isEqualTo("Bla bla bla");
        assertThat(nonSpecificItem.getQuantity()).isEqualTo(20);
        assertThat(nonSpecificItem.getId()).isEqualTo(itemAdded.getId());
    }

    private void mockPendingShipmentWithItems() throws IOException {
        mockPendingShipment();
        mockPendingShipmentFiltered();
        mockGetItemFromDetails("IMEI", "356482100542414");
        mockGetItemFromDetails("IMEI", "357218607552335");
        mockGetItemFromDetails("SERIALNO", "352986116114619");
        mockGetItemFromDetails("IMEI", "357573873388743");
        mockGetItemFromDetails("IMEI", "355178630911027");
        mockGetStore(7859);
    }

    private void mockPendingShipment() throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/items/list?storeId=7859&status=PENDING_SHIPMENT&page=0&size=100&sortBy=itemNumber&sortDirection=ASC"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/stock/pendingshipment.json"))));
    }

    private void mockPendingShipmentFiltered() throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/items/list?itemGroupId=AM35&storeId=7859&status=PENDING_SHIPMENT&page=0&size=100&sortBy=itemNumber&sortDirection=ASC"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/stock/pendingshipmentAM35.json"))));
    }

    private void mockGetItemFromDetails(String type, String value) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/item/" + type + "/" + value + "/unit"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/itemdetails/" + value + ".json"))));
    }

    private void mockGetItemFromDetails(Long stockItemId) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/item/" + stockItemId + "/unit"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/itemdetails/212541.json"))));
    }

    private void mockFullEmptyShipment() throws IOException {
        mockPendingShipmentWithItems();
        mockGetItemFromDetails(212541L);
        mockGetItemFromDetails(212562L);
        mockGetItemFromDetails(212566L);
        mockGetItemFromDetails(212537L);
        mockGetItemFromDetails(212538L);
        mockGetItemFromDetails(212549L);
        mockGetItemFromDetails(212439L);
        mockGetItemFromDetails(212440L);
        mockGetItemFromDetails(212441L);
        mockGetItemFromDetails(212442L);
    }

    private void mockItemScan(final String identifier) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/item/scan/" + identifier))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/itemscan/" + identifier + ".json"))));
    }
}
