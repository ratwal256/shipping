package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.model.stock.SerialDetail;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.BaseTest;
import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.entities.Shipment;
import dk.nuuday.smrbo.shipping.entities.StoreOrder;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItem;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItemShipment;
import dk.nuuday.smrbo.shipping.entities.StoreTransferItem;
import dk.nuuday.smrbo.shipping.model.ShipmentType;
import dk.nuuday.smrbo.shipping.model.receiving.Action;
import dk.nuuday.smrbo.shipping.model.receiving.Destination;
import dk.nuuday.smrbo.shipping.model.receiving.ScannedItemResponse;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetailsType;
import dk.nuuday.smrbo.shipping.model.shipment.store.ScannedItem;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipment;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentItem;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentsResponse;
import dk.nuuday.smrbo.shipping.repositories.BasketItemRepository;
import dk.nuuday.smrbo.shipping.repositories.BasketRepository;
import dk.nuuday.smrbo.shipping.repositories.ShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreTransferItemRepository;
import org.jetbrains.annotations.NotNull;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class StoreShipmentControllerTest extends BaseTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private StoreOrderRepository storeOrderRepository;
    @Autowired
    private StoreOrderItemRepository storeOrderItemRepository;
    @Autowired
    private ShipmentRepository shipmentRepository;
    @Autowired
    private StoreOrderItemShipmentRepository storeOrderItemShipmentRepository;
    @Autowired
    private StoreTransferItemRepository storeTransferItemRepository;
    @Autowired
    private BasketRepository basketRepository;
    @Autowired
    private BasketItemRepository basketItemRepository;

    @BeforeEach
    void cleanupBeforeEachTest() {
        basketItemRepository.deleteAll();
        basketRepository.deleteAll();
        storeTransferItemRepository.deleteAll();
        storeOrderItemShipmentRepository.deleteAll();
        shipmentRepository.deleteAll();
        storeOrderItemRepository.deleteAll();
        storeOrderRepository.deleteAll();
    }

    @DisplayName("Test get history")
    @Test
    void testGetHistory() throws IOException {

        var shipment1 = createShipmentWithNonSerializedItem(LocalDate.now().minusDays(1), "351234567891", 7858);
        var shipment2 = createShipmentWithNonSerializedItem(LocalDate.now().minusDays(2), "351234567892", 7858);
        var shipment3 = createShipmentWithNonSerializedItem(LocalDate.now().minusDays(3), "351234567893", 7858);
        var shipment4 = createShipmentWithNonSerializedItem(LocalDate.now().minusDays(4), "351234567894", 7858);
        shipment4.setStatus(StoreShipmentStatus.COMPLETED);
        shipmentRepository.save(shipment4);

        var response = template.exchange("/v1/shipment/store/7858/history?page=0&size=100", HttpMethod.GET, null, StoreShipmentsResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTotalShipmentsCount()).isEqualTo(4);
        assertThat(response.getBody().getShipments().get(0).getStoreShipmentId()).isEqualTo(shipment1.getId());

        response = template.exchange("/v1/shipment/store/7858/history?page=1&size=1", HttpMethod.GET, null, StoreShipmentsResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTotalShipmentsCount()).isEqualTo(4);
        assertThat(response.getBody().getShipments().get(0).getStoreShipmentId()).isEqualTo(shipment2.getId());

        response = template.exchange("/v1/shipment/store/7858/history?page=0&size=1&status=COMPLETED", HttpMethod.GET, null, StoreShipmentsResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTotalShipmentsCount()).isEqualTo(1);
        assertThat(response.getBody().getShipments().get(0).getStoreShipmentId()).isEqualTo(shipment4.getId());

        // We can't modify createdAt because it is handled by JPA, so we can only
        // test that we don't get the shipments created today.
        var yesterday = LocalDate.now().minusDays(1).toString();
        response = template.exchange("/v1/shipment/store/7858/history?page=0&size=100&fromDate=" + yesterday + "&toDate=" + yesterday, HttpMethod.GET, null, StoreShipmentsResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTotalShipmentsCount()).isZero();
    }

    @DisplayName("Test confirm quantity")
    @Test
    void inputValidationForConfirmQuantity() throws IOException {
        var response = template.exchange("/v1/shipment/store/12345678/item/1234/quantity/2", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getMessage()).isEqualTo("Found no shipment with trackingNumber 12345678");

        Shipment shipment = createShipmentWithNonSerializedItem();

        response = template.exchange("/v1/shipment/store/35123456789/item/1234/quantity/2", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Found no item with EAN 1234 in shipment with trackingNumber 35123456789");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        mockItemScan("8806090839344");
        mockStockAdd("600948", "35123456789", 7858);
        response = template.exchange("/v1/shipment/store/35123456789/item/8806090839344", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Item added to stock");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getBody().getAction()).isEqualTo(Action.ADD_TO_STOCK);

        response = template.exchange("/v1/shipment/store/35123456789/item/8806090839344/quantity/0", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Confirmed quantity must be higher than expected quantity 1");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        response = template.exchange("/v1/shipment/store/35123456789/item/8806090839344/quantity/2", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Quantity of EAN 8806090839344 changed to 2");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getBody().getAction()).isEqualTo(Action.ADD_TO_STOCK);
        assertThat(response.getBody().getSendTo()).isEqualTo(Destination.DISPLAY);
        assertThat(response.getBody().getItem().getReceivedQuantity()).isEqualTo(2);
        assertThat(response.getBody().getItem().getExpectedQuantity()).isEqualTo(1);
        assertThat(response.getBody().getItem().getDescription()).isEqualTo("Samsung Galaxy S21 Ultra Smart Clear View Cover, black");
    }

    @DisplayName("Test add unexpected input validation")
    @Test
    void testAddUnexpectedInputValidation() throws IOException {
        var response = template.exchange("/v1/shipment/store/12345678/item/1234/unexpected", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getMessage()).isEqualTo("Found no shipment with trackingNumber 12345678");

        mockGetStore(7859);
        createShipmentWithIphone();
        mockIrisGetProductInfoEan("194253324065");
        mockGetItemDetails("602349");
        mockItemScan("194253324065");
        mockItemScan("194252707203");
        mockItemScan("194253324065");

        response = template.exchange("/v1/shipment/store/35123456790/item/194252707203/unexpected", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Item with EAN number 194252707203 was expected in shipment");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        mockItemScan("694252707203");
        response = template.exchange("/v1/shipment/store/35123456790/item/694252707203/unexpected", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("EAN number 694252707203 is not known by IRIS");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        response = template.exchange("/v1/shipment/store/35123456790/item/194253324065/unexpected", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("EAN number 194253324065 requires serialno to be specified");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
    }

    @DisplayName("Test add unexpected item without serial")
    @Test
    void testAddUnexpectedWithoutSerial() throws IOException {

        var shipment = createShipmentWithIphone();
        mockIrisGetProductInfoEan("8806090839344");
        mockGetItemDetails("600948");
        mockGetStore(7859);
        mockItemScan("8806090839344");

        mockStockAdd("600948", "35123456790", 7859);

        var response = template.exchange("/v1/shipment/store/35123456790/item/8806090839344/unexpected", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Unexpected item with EAN number 8806090839344 added");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var storeShipment = response.getBody().getShipment();
        assertThat(storeShipment).isNotNull();
        assertThat(storeShipment.getItems()).hasSize(2);

        var newItem = storeShipment.getItems().stream().filter(item -> item.getItemNumber().equals("600948")).findFirst().orElse(null);
        assertThat(newItem).isNotNull();
        assertThat(newItem.getItemNumber()).isEqualTo("600948");
        assertThat(newItem.getDescription()).isEqualTo("Samsung Galaxy S21 Ultra Smart Clear View Cover, black");
        assertThat(newItem.getExpectedQuantity()).isZero();
        assertThat(newItem.getReceivedQuantity()).isEqualTo(1);
        assertThat(newItem.getSendTo()).isEqualTo(Destination.UNEXPECTED);
    }

    @DisplayName("Test add unexpected item with serial")
    @Test
    void testAddUnexpectedWithSerial() throws IOException {

        var shipment = createShipmentWithNonSerializedItem();

        mockIrisGetProductInfoEan("194252707203");
        mockGetItemDetails("601575");

        mockStockAddWithSerial("601575", "35123456789", 7858, "IMEI", "357590497672740");

        var response = template.exchange("/v1/shipment/store/35123456789/item/194252707203/unexpected", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("EAN number 194252707203 requires serialno to be specified");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        response = template.exchange("/v1/shipment/store/35123456789/item/194252707203/unexpected?serialno=357590497672740", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Unexpected item with EAN number 194252707203 added");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        var storeShipment = response.getBody().getShipment();
        assertThat(storeShipment).isNotNull();
        assertThat(storeShipment.getItems()).hasSize(3);

        var newItem = storeShipment.getItems().stream().filter(item -> item.getItemNumber().equals("601575")).findFirst().orElse(null);
        assertThat(newItem).isNotNull();
        assertThat(newItem.getItemNumber()).isEqualTo("601575");
        assertThat(newItem.getDescription()).isEqualTo("iPhone 13 128GB Midnat");
        assertThat(newItem.getExpectedQuantity()).isZero();
        assertThat(newItem.getReceivedQuantity()).isEqualTo(1);
        assertThat(newItem.getReceivedSerialDetails()).hasSize(1);
        assertThat(newItem.getReceivedSerialDetails().get(0).getValue()).isEqualTo("357590497672740");
        assertThat(newItem.getReceivedSerialDetails().get(0).getType()).isEqualTo(SerialDetailsType.IMEI);
        assertThat(newItem.getSendTo()).isEqualTo(Destination.UNEXPECTED);

        // Add same item again, this time it should be rejected
        response = template.exchange("/v1/shipment/store/35123456789/item/194252707203/unexpected?serialno=357590497672740", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Serial number 357590497672740 has already been scanned");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
    }

    @DisplayName("Test add unexpected item with unknown serial where item is expected")
    @Test
    void testAddUnexpectedWithSerialWithSameItemExpected() throws IOException {

        var shipment = createShipmentWithIphone();

        mockIrisGetProductInfoEan("194252707203");
        mockGetItemDetails("601575");
        mockItemScan("194252707203");
        mockGetStore(7859);

        mockStockAddWithSerial("601575", "35123456790", 7859, "IMEI", "353291073374611");

        var response = template.exchange("/v1/shipment/store/35123456790/item/194252707203/unexpected?serialno=353291073374611", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Unexpected item with EAN number 194252707203 added");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        var storeShipment = response.getBody().getShipment();
        assertThat(storeShipment).isNotNull();
        assertThat(storeShipment.getItems()).hasSize(2);

        var newItem = storeShipment.getItems().stream().filter(item -> item.getItemNumber().equals("601575") && item.getSendTo() == Destination.UNEXPECTED).findFirst().orElse(null);
        assertThat(newItem).isNotNull();
        assertThat(newItem.getItemNumber()).isEqualTo("601575");
        assertThat(newItem.getDescription()).isEqualTo("iPhone 13 128GB Midnat");
        assertThat(newItem.getExpectedQuantity()).isZero();
        assertThat(newItem.getReceivedQuantity()).isEqualTo(1);
        assertThat(newItem.getReceivedSerialDetails()).hasSize(1);
        assertThat(newItem.getReceivedSerialDetails().get(0).getValue()).isEqualTo("353291073374611");
        assertThat(newItem.getReceivedSerialDetails().get(0).getType()).isEqualTo(SerialDetailsType.IMEI);
        assertThat(newItem.getSendTo()).isEqualTo(Destination.UNEXPECTED);

        var expectedItem = storeShipment.getItems().stream().filter(item -> item.getItemNumber().equals("601575") && item.getSendTo() == null).findFirst().orElse(null);
        assertThat(expectedItem).isNotNull();
    }

    @DisplayName("Test that scan item with unknown shipment gives input error")
    @Test
    void scanItemWithUknownShipment() {
        var response = template.exchange("/v1/shipment/store/12345678/item/1234", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getMessage()).isEqualTo("Found no shipment with trackingNumber 12345678");
    }

    @DisplayName("Test successful scan of item without serial info")
    @Test
    void scanItemWithoutSerialInfo() throws IOException {

        Shipment shipment = createShipmentWithNonSerializedItem();

        mockStockAdd("600948", "35123456789", 7858);

        mockItemScan("8806090839344");
        var response = template.exchange("/v1/shipment/store/35123456789/item/8806090839344", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Item added to stock");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getBody().getAction()).isEqualTo(Action.ADD_TO_STOCK);

        ScannedItem item = response.getBody().getItem();
        assertThat(item.getItemNumber()).isEqualTo("600948");
        assertThat(item.getSerialDetails()).isEmpty();
        assertThat(item.getExpectedQuantity()).isEqualTo(2);
        assertThat(item.getReceivedQuantity()).isEqualTo(1);
        assertThat(item.getProductType()).isEqualTo("Accessories");
        assertThat(item.getDescription()).isEqualTo("Samsung Galaxy S21 Ultra Smart Clear View Cover, black");

        var shipmentInfo = response.getBody().getShipment();

        assertThat(shipmentInfo.getItems()).hasSize(2);

        var firstItem = shipmentInfo.getItems().get(0);
        assertThat(firstItem.getItemNumber()).isEqualTo("600948");
        assertThat(firstItem.getEan()).isEqualTo("8806090839344");
        assertThat(firstItem.getExpectedQuantity()).isEqualTo(1);
        assertThat(firstItem.getReceivedQuantity()).isEqualTo(1);
        assertThat(firstItem.getExpectedSerialDetails()).isEmpty();
        assertThat(firstItem.getReceivedSerialDetails()).isEmpty();
        assertThat(firstItem.getSerialType()).isEqualTo(SerialDetailsType.NONE);

        var secondItem = shipmentInfo.getItems().get(1);
        assertThat(secondItem.getItemNumber()).isEqualTo("600948");
        assertThat(secondItem.getEan()).isEqualTo("8806090839344");
        assertThat(secondItem.getExpectedQuantity()).isEqualTo(1);
        assertThat(secondItem.getReceivedQuantity()).isEqualTo(0);

        response = template.exchange("/v1/shipment/store/35123456789/item/8806090839344", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getBody().getAction()).isEqualTo(Action.ADD_TO_STOCK);
        assertThat(response.getBody().getMessage()).isEqualTo("Item added to stock");

        shipmentInfo = response.getBody().getShipment();
        secondItem = shipmentInfo.getItems().get(1);
        assertThat(secondItem.getItemNumber()).isEqualTo("600948");
        assertThat(secondItem.getEan()).isEqualTo("8806090839344");
        assertThat(secondItem.getExpectedQuantity()).isEqualTo(1);
        assertThat(secondItem.getReceivedQuantity()).isEqualTo(1);

        item = response.getBody().getItem();
        assertThat(item.getItemNumber()).isEqualTo("600948");
        assertThat(item.getSerialDetails()).isEmpty();
        assertThat(item.getExpectedQuantity()).isEqualTo(2);
        assertThat(item.getReceivedQuantity()).isEqualTo(2);

        response = template.exchange("/v1/shipment/store/35123456789/item/8806090839344", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getAction()).isEqualTo(Action.ERROR_TOO_MANY_ITEMS);
        assertThat(response.getBody().getSendTo()).isEqualTo(Destination.DISPLAY);
        assertThat(response.getBody().getMessage()).isEqualTo("Already registered the expected 2 items of Samsung Galaxy S21 Ultra Smart Clear View Cover, black");

        item = response.getBody().getItem();
        assertThat(item.getItemNumber()).isEqualTo("600948");
        assertThat(item.getSerialDetails()).isEmpty();
        assertThat(item.getProductType()).isEqualTo("Accessories");
        assertThat(item.getDescription()).isEqualTo("Samsung Galaxy S21 Ultra Smart Clear View Cover, black");
        assertThat(item.getExpectedQuantity()).isEqualTo(2);
        assertThat(item.getReceivedQuantity()).isEqualTo(2); // Still 2, since we did not add the third item

        shipmentInfo = response.getBody().getShipment();

        assertThat(shipmentInfo.getItems()).hasSize(2);

        firstItem = shipmentInfo.getItems().get(0);
        assertThat(firstItem.getItemNumber()).isEqualTo("600948");
        assertThat(firstItem.getEan()).isEqualTo("8806090839344");
        assertThat(firstItem.getExpectedQuantity()).isEqualTo(1);
        assertThat(firstItem.getReceivedQuantity()).isEqualTo(1);
        assertThat(firstItem.getExpectedSerialDetails()).isEmpty();
        assertThat(firstItem.getReceivedSerialDetails()).isEmpty();
    }

    @DisplayName("Test successful scan of item with IMEI")
    @Test
    void scanItemWithImeiInfo() throws IOException {

        Shipment shipment = createShipmentWithIphone();
        mockStockAddWithSerial("601575", "35123456790", 7859, "IMEI", "357590497672740");

        var response = template.exchange("/v1/shipment/store/35123456790/item/194252707203", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getAction()).isEqualTo(Action.SCAN_SERIAL_NO);
        assertThat(response.getBody().getItem().getSerialDetailsType()).isEqualTo(SerialDetailsType.IMEI);
        assertThat(response.getBody().getMessage()).isEqualTo("Identifier 194252707203 is EAN, but serial no/IMEI is expected for item");

        assertThat(response.getBody().getShipment().getItems().get(0).getSendTo()).isNull();

        mockItemScan("910562100073566");
        response = template.exchange("/v1/shipment/store/35123456790/item/910562100073566", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("IMEI 910562100073566 not found in shipment");
        assertThat(response.getBody().getAction()).isEqualTo(Action.UNKNOWN_IMEI);
        assertThat(response.getBody().getSendTo()).isEqualTo(Destination.RETRY);
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);

        mockItemScan("357590497672740");
        response = template.exchange("/v1/shipment/store/35123456790/item/357590497672740", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Item added to stock");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        assertThat(response.getBody().getShipment().getItems().get(0).getSendTo()).isEqualTo(Destination.STOCK);

        ScannedItem item = response.getBody().getItem();
        assertThat(item.getItemNumber()).isEqualTo("601575");
        assertThat(item.getSerialDetails()).isNotNull();
        assertThat(item.getDescription()).isEqualTo("iPhone 13 128GB Midnat");
        assertThat(item.getProductType()).isEqualTo("Terminals");
        assertThat(item.getExpectedQuantity()).isEqualTo(2);
        assertThat(item.getReceivedQuantity()).isEqualTo(1);

        var shipmentInfo = response.getBody().getShipment();

        assertThat(shipmentInfo.getItems()).hasSize(1);

        var firstItem = shipmentInfo.getItems().get(0);
        assertThat(firstItem.getItemNumber()).isEqualTo("601575");
        assertThat(firstItem.getEan()).isEqualTo("194252707203");
        assertThat(firstItem.getExpectedQuantity()).isEqualTo(2);
        assertThat(firstItem.getReceivedQuantity()).isEqualTo(1);

        assertThat(firstItem.getSerialType()).isEqualTo(SerialDetailsType.IMEI);

        assertThat(firstItem.getExpectedSerialDetails()).hasSize(2);

        assertThat(firstItem.getExpectedSerialDetails().get(0).getValue()).isEqualTo("357590497672740");
        assertThat(firstItem.getExpectedSerialDetails().get(0).getType()).isEqualTo(SerialDetailsType.IMEI);

        assertThat(firstItem.getReceivedSerialDetails()).hasSize(1);

        assertThat(firstItem.getReceivedSerialDetails().get(0).getValue()).isEqualTo("357590497672740");
        assertThat(firstItem.getReceivedSerialDetails().get(0).getType()).isEqualTo(SerialDetailsType.IMEI);

        // Scan same IMEI again
        response = template.exchange("/v1/shipment/store/35123456790/item/357590497672740", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getAction()).isEqualTo(Action.DUPLICATE_ITEM);
        assertThat(response.getBody().getMessage()).isEqualTo("Identifier 357590497672740 already registered");

        List<SerialDetail> serialDetails = response.getBody().getItem().getSerialDetails();
        assertThat(serialDetails).hasSize(1);
        assertThat(serialDetails.get(0).getValue()).isEqualTo("357590497672740");
        assertThat(serialDetails.get(0).getType()).isEqualTo(SerialDetail.TypeEnum.IMEI);
    }

    @DisplayName("Test error scenario with scan of item with IMEI from another shipment")
    @Test
    void scanItemWithImeiInfoFromOtherShipment() throws IOException {

        createShipmentWithIphone();
        var shipment = createShipmentWithNonSerializedItem();
        shipment.setStoreId(7859);
        shipmentRepository.save(shipment);
        mockStockAddWithSerial("601575", "35123456789", 7859, "IMEI", "357590497672740");

        mockItemScan("357590497672740");
        var response = template.exchange("/v1/shipment/store/35123456789/item/357590497672740", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getBody().getAction()).isEqualTo(Action.ADD_TO_STOCK);
        assertThat(response.getBody().getMessage()).isEqualTo("Item added to stock");
    }

    @DisplayName("Test successful scan of item with serial number")
    @Test
    void scanItemWithSerialNumber() throws IOException {

        var shipment = Shipment.builder()
            .storeId(7859)
            .type(ShipmentType.FROM_WAREHOUSE)
            .shippedDate(LocalDate.now().minusDays(1))
            .trackingNumber("35123456790")
            .status(StoreShipmentStatus.DELIVERED)
            .build();
        shipmentRepository.save(shipment);

        var storeOrder = StoreOrder.builder()
            .storeId(7859)
            .reference("ref2")
            .requisitionNumber(1235)
            .build();
        storeOrderRepository.save(storeOrder);

        var storeOrderItem = StoreOrderItem.builder()
            .storeOrder(storeOrder)
            .itemNumber("602349")
            .reference("itemref2")
            .description("item")
            .quantityShipped(1)
            .quantity(1)
            .manualQuantity(2)
            .automaticQuantity(0)
            .headquarterQuantity(0)
            .expectedDeliveryDate(LocalDate.now())
            .build();
        storeOrderItemRepository.save(storeOrderItem);

        var storeOrderItemShipment = StoreOrderItemShipment.builder()
            .storeOrderItem(storeOrderItem)
            .shipment(shipment)
            .quantity(1)
            .serialNumbers(List.of("XX0Y12X3X4XX"))
            .build();
        storeOrderItemShipmentRepository.save(storeOrderItemShipment);

        mockGetItemDetails("602349");
        mockStockAddWithSerial("602349", "35123456790", 7859, "SERIALNO", "XX0Y12X3X4XX");

        mockItemScan("194253324065");
        var response = template.exchange("/v1/shipment/store/35123456790/item/194253324065", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getAction()).isEqualTo(Action.SCAN_SERIAL_NO);
        assertThat(response.getBody().getItem().getSerialDetailsType()).isEqualTo(SerialDetailsType.SERIALNO);
        assertThat(response.getBody().getMessage()).isEqualTo("Identifier 194253324065 is EAN, but serial no/IMEI is expected for item");

        mockItemScan("XX0Y12X3X4XX");
        response = template.exchange("/v1/shipment/store/35123456790/item/XX0Y12X3X4XX", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Item added to stock");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        ScannedItem item = response.getBody().getItem();
        assertThat(item.getItemNumber()).isEqualTo("602349");
        assertThat(item.getSerialDetails()).isNotNull();
        assertThat(item.getDescription()).isEqualTo("Apple AirPods (3rd generation) with Lightning Charging Case");
        assertThat(item.getProductType()).isEqualTo("Accessories");
        assertThat(item.getExpectedQuantity()).isEqualTo(1);
        assertThat(item.getReceivedQuantity()).isEqualTo(1);

        var shipmentInfo = response.getBody().getShipment();

        assertThat(shipmentInfo.getItems()).hasSize(1);

        var firstItem = shipmentInfo.getItems().get(0);
        assertThat(firstItem.getItemNumber()).isEqualTo("602349");
        assertThat(firstItem.getEan()).isEqualTo("194253324065");
        assertThat(firstItem.getExpectedQuantity()).isEqualTo(1);
        assertThat(firstItem.getReceivedQuantity()).isEqualTo(1);

        assertThat(firstItem.getSerialType()).isEqualTo(SerialDetailsType.SERIALNO);

        assertThat(firstItem.getExpectedSerialDetails()).hasSize(1);

        assertThat(firstItem.getExpectedSerialDetails().get(0).getValue()).isEqualTo("XX0Y12X3X4XX");
        assertThat(firstItem.getExpectedSerialDetails().get(0).getType()).isEqualTo(SerialDetailsType.SERIALNO);

        assertThat(firstItem.getReceivedSerialDetails()).hasSize(1);

        assertThat(firstItem.getReceivedSerialDetails().get(0).getValue()).isEqualTo("XX0Y12X3X4XX");
        assertThat(firstItem.getReceivedSerialDetails().get(0).getType()).isEqualTo(SerialDetailsType.SERIALNO);

        assertThat(response.getBody().getShipment().getStatus()).isEqualTo(StoreShipmentStatus.COMPLETED);

        // Scan same IMEI again
        response = template.exchange("/v1/shipment/store/35123456790/item/XX0Y12X3X4XX", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getAction()).isEqualTo(Action.DUPLICATE_ITEM);
        assertThat(response.getBody().getMessage()).isEqualTo("Identifier XX0Y12X3X4XX already registered");
    }

    @DisplayName("Test successful get store shipment info")
    @Test
    void getStoreShipmentInfo() throws IOException {

        var shipment = Shipment.builder()
            .storeId(7859)
            .type(ShipmentType.FROM_WAREHOUSE)
            .shippedDate(LocalDate.now().minusDays(1))
            .status(StoreShipmentStatus.CREATED)
            .trackingNumber("35123456790")
            .build();
        shipmentRepository.save(shipment);

        var storeOrder = StoreOrder.builder()
            .storeId(7859)
            .reference("ref2")
            .requisitionNumber(1235)
            .build();
        storeOrderRepository.save(storeOrder);

        var storeOrderItem = StoreOrderItem.builder()
            .storeOrder(storeOrder)
            .itemNumber("601575")
            .reference("itemref2")
            .description("item")
            .quantityShipped(1)
            .quantity(1)
            .manualQuantity(2)
            .automaticQuantity(0)
            .headquarterQuantity(0)
            .expectedDeliveryDate(LocalDate.now())
            .build();
        storeOrderItemRepository.save(storeOrderItem);

        var storeOrderItemShipment = StoreOrderItemShipment.builder()
            .storeOrderItem(storeOrderItem)
            .shipment(shipment)
            .quantity(1)
            .serialNumbers(List.of("357590497672740"))
            .build();
        storeOrderItemShipmentRepository.save(storeOrderItemShipment);

        mockGetItemDetails("601575");

        var response = template.exchange("/v1/shipment/store/shipments?storeId=7859", HttpMethod.GET, null, StoreShipmentsResponse.class);
        assertThat(response).isNotNull();

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getShipments()).isNotNull();
        assertThat(response.getBody().getShipments()).hasSize(1);
        StoreShipment storeShipment = response.getBody().getShipments().get(0);
        assertThat(storeShipment.getStoreId()).isEqualTo(7859);
        assertThat(storeShipment.getStatus()).isEqualTo(StoreShipmentStatus.CREATED);

        assertThat(storeShipment.getItems()).hasSize(1);
        StoreShipmentItem storeShipmentItem = storeShipment.getItems().get(0);
        assertThat(storeShipmentItem.getReceivedSerialDetails()).isEmpty();
        assertThat(storeShipmentItem.getExpectedSerialDetails()).hasSize(1);
    }

    @DisplayName("Test successful get store shipment info for store transfer")
    @Test
    void getStoreTransferShipment() throws IOException {
        mockGetStore(7858);

        var shipment = Shipment.builder()
            .storeId(7859)
            .senderStoreId(7858)
            .type(ShipmentType.FROM_STORE)
            .shippedDate(LocalDate.now().minusDays(1))
            .status(StoreShipmentStatus.CREATED)
            .trackingNumber("35123456791")
            .build();
        shipmentRepository.save(shipment);

        var storeTransferItem = StoreTransferItem.builder()
            .itemNumber("601575")
            .quantity(1)
            .serialNumbers(List.of("357590497672740"))
            .shipment(shipment)
            .build();
        storeTransferItemRepository.save(storeTransferItem);

        mockGetItemDetails("601575");

        var response = template.exchange("/v1/shipment/store/shipments?fromStoreId=7858", HttpMethod.GET, null, StoreShipmentsResponse.class);
        assertThat(response).isNotNull();

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getShipments()).isNotNull();
        assertThat(response.getBody().getShipments()).hasSize(1);
        StoreShipment storeShipment = response.getBody().getShipments().get(0);
        assertThat(storeShipment.getStoreId()).isEqualTo(7859);
        assertThat(storeShipment.getSenderStoreId()).isEqualTo(7858);
        assertThat(storeShipment.getSender()).isEqualTo("YouSee Lyngby");
        assertThat(storeShipment.getStatus()).isEqualTo(StoreShipmentStatus.CREATED);

        assertThat(storeShipment.getItems()).hasSize(1);
        StoreShipmentItem storeShipmentItem = storeShipment.getItems().get(0);
        assertThat(storeShipmentItem.getReceivedSerialDetails()).isEmpty();
        assertThat(storeShipmentItem.getExpectedSerialDetails()).hasSize(1);
    }

    @DisplayName("Test unexpected item with serial required")
    @Test
    void testUnexpectedEanScanWithSerialRequired() throws IOException {

        var shipment = Shipment.builder()
            .storeId(7859)
            .type(ShipmentType.FROM_WAREHOUSE)
            .shippedDate(LocalDate.now().minusDays(1))
            .trackingNumber("35123456790")
            .status(StoreShipmentStatus.DELIVERED)
            .build();
        shipmentRepository.save(shipment);

        var storeOrder = StoreOrder.builder()
            .storeId(7859)
            .reference("ref2")
            .requisitionNumber(1235)
            .build();
        storeOrderRepository.save(storeOrder);

        var storeOrderItem = StoreOrderItem.builder()
            .storeOrder(storeOrder)
            .itemNumber("602349")
            .reference("itemref2")
            .description("item")
            .quantityShipped(1)
            .quantity(1)
            .manualQuantity(2)
            .automaticQuantity(0)
            .headquarterQuantity(0)
            .expectedDeliveryDate(LocalDate.now())
            .build();
        storeOrderItemRepository.save(storeOrderItem);

        var storeOrderItemShipment = StoreOrderItemShipment.builder()
            .storeOrderItem(storeOrderItem)
            .shipment(shipment)
            .quantity(1)
            .serialNumbers(List.of("X0XXXX00033"))
            .build();
        storeOrderItemShipmentRepository.save(storeOrderItemShipment);

        mockGetItemDetails("601575");
        mockIrisGetProductInfoEan("194252707203");

        mockItemScan("194252707203");
        var response = template.exchange("/v1/shipment/store/35123456790/item/194252707203", HttpMethod.PUT, null, ScannedItemResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getBody().getAction()).isEqualTo(Action.SCAN_SERIAL_NO);
        assertThat(response.getBody().getMessage()).isEqualTo("Identifier 194252707203 is EAN, but serial no/IMEI is expected for item");

        assertThat(response.getBody().getShipment().getStatus()).isEqualTo(StoreShipmentStatus.DELIVERED);
    }

    @DisplayName("Test complete shipment")
    @Test
    void completeShipment() throws IOException {

        createShipmentWithNonSerializedItem();

        var response = template.exchange("/v1/shipment/store/35123456789/complete", HttpMethod.POST, null, StoreShipmentResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Shipment completed");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getBody().getShipment().getStatus()).isEqualTo(StoreShipmentStatus.COMPLETED);

        response = template.exchange("/v1/shipment/store/35123456789/complete", HttpMethod.POST, null, StoreShipmentResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Shipment was already completed");
        assertThat(response.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
    }

    @NotNull
    private Shipment createShipmentWithNonSerializedItem() throws IOException {
        return createShipmentWithNonSerializedItem(LocalDate.now().minusDays(1), "35123456789", 7858);
    }

    @NotNull
    private Shipment createShipmentWithNonSerializedItem(LocalDate shippedDate, String trackingNumber, int storeId) throws IOException {
        mockGetStore(storeId);
        var shipment = Shipment.builder()
            .storeId(storeId)
            .type(ShipmentType.FROM_WAREHOUSE)
            .shippedDate(shippedDate)
            .trackingNumber(trackingNumber)
            .status(StoreShipmentStatus.CREATED)
            .build();
        shipmentRepository.save(shipment);
        shipment.setCreatedAt(shippedDate.minusDays(1).atTime(11, 0));
        shipmentRepository.saveAndFlush(shipment);

        var storeOrder = StoreOrder.builder()
            .storeId(storeId)
            .reference(UUID.randomUUID().toString())
            .requisitionNumber(1234)
            .build();
        storeOrderRepository.save(storeOrder);

        var storeOrderItem = StoreOrderItem.builder()
            .storeOrder(storeOrder)
            .itemNumber("600948")
            .reference(UUID.randomUUID().toString())
            .quantityShipped(1)
            .description("item")
            .quantity(1)
            .manualQuantity(1)
            .automaticQuantity(0)
            .headquarterQuantity(0)
            .expectedDeliveryDate(LocalDate.now())
            .build();
        storeOrderItemRepository.save(storeOrderItem);

        var storeOrderItem2 = StoreOrderItem.builder()
            .storeOrder(storeOrder)
            .itemNumber("600948")
            .reference(UUID.randomUUID().toString())
            .quantityShipped(1)
            .description("item")
            .quantity(1)
            .manualQuantity(1)
            .automaticQuantity(0)
            .headquarterQuantity(0)
            .expectedDeliveryDate(LocalDate.now())
            .build();
        storeOrderItemRepository.save(storeOrderItem2);

        storeOrderItemShipmentRepository.save(StoreOrderItemShipment.builder()
            .storeOrderItem(storeOrderItem)
            .shipment(shipment)
            .quantity(1)
            .build());

        storeOrderItemShipmentRepository.save(StoreOrderItemShipment.builder()
            .storeOrderItem(storeOrderItem2)
            .shipment(shipment)
            .quantity(1)
            .build());

        mockGetItemDetails("600948");
        mockStockAdd("600948", trackingNumber, storeId);
        mockIrisGetProductInfoEan("8806090839344");

        return shipment;
    }

    @NotNull
    private Shipment createShipmentWithIphone() throws IOException {
        var shipment = Shipment.builder()
            .storeId(7859)
            .type(ShipmentType.FROM_WAREHOUSE)
            .shippedDate(LocalDate.now().minusDays(1))
            .trackingNumber("35123456790")
            .status(StoreShipmentStatus.DELIVERED)
            .build();
        shipmentRepository.save(shipment);

        var storeOrder = StoreOrder.builder()
            .storeId(7859)
            .reference("ref2")
            .requisitionNumber(1235)
            .build();
        storeOrderRepository.save(storeOrder);

        var storeOrderItem = StoreOrderItem.builder()
            .storeOrder(storeOrder)
            .itemNumber("601575")
            .reference("itemref2")
            .description("item")
            .quantity(2)
            .manualQuantity(2)
            .automaticQuantity(0)
            .headquarterQuantity(0)
            .quantityShipped(2)
            .expectedDeliveryDate(LocalDate.now())
            .build();
        storeOrderItemRepository.save(storeOrderItem);

        var storeOrderItemShipment = StoreOrderItemShipment.builder()
            .storeOrderItem(storeOrderItem)
            .shipment(shipment)
            .quantity(2)
            .serialNumbers(List.of("357590497672740", "012667004265619"))
            .build();
        storeOrderItemShipmentRepository.save(storeOrderItemShipment);

        mockGetItemDetails("601575");
        mockIrisGetProductInfoEan("194252707203");
        return shipment;
    }

    private void mockStockAdd(String itemNumber, String trackingNumber, Integer storeId) throws IOException {
        stubFor(post(urlEqualTo("/mockStock/v1/management/stock-item-non-serial"))
            .withRequestBody(containing("ITEM_RECEIVED_FROM_SUPPLIER"))
            .withRequestBody(containing("SHIPMENT_ID"))
            .withRequestBody(containing(trackingNumber))
            .withRequestBody(containing(String.valueOf(storeId)))
            .withRequestBody(containing(itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/stockadd.json"))));
    }

    private void mockItemScan(String scan) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/item/scan/" + scan))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/itemscan/" + scan + ".json"))));
    }

    private void mockStockAddWithSerial(String itemNumber, String trackingNumber, Integer storeId, String serialType, String serial) throws IOException {
        stubFor(post(urlEqualTo("/mockStock/v1/management/stock-item"))
            .withRequestBody(containing("ITEM_RECEIVED_FROM_SUPPLIER"))
            .withRequestBody(containing("SHIPMENT_ID"))
            .withRequestBody(containing(trackingNumber))
            .withRequestBody(containing(String.valueOf(storeId)))
            .withRequestBody(containing(itemNumber))
            .withRequestBody(containing("serialDetail"))
            .withRequestBody(containing(serialType))
            .withRequestBody(containing(serial))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/stockadd.json"))));
    }
}
