package dk.nuuday.smrbo.shipping;

import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerDetails;
import dk.nuuday.smrbo.shipping.model.shipment.customer.CustomerShipmentRequest;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryAddress;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryDetails;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryItem;
import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryMethod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.delete;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;

public abstract class BaseTest {

    public static CustomerShipmentRequest buildShipmentRequest() {
        final var customerDetails = CustomerDetails.builder()
            .email("test@tdc.dk")
            .mobileNumber("22222222")
            .name("Customer Name")
            .build();

        final var deliveryAddress = DeliveryAddress.builder().addressLine1("Street name 1").addressLine2("2100 City").build();

        final var deliveryDetails = DeliveryDetails.builder()
            .partialDeliveryAllowed(false)
            .deliveryAddress(deliveryAddress)
            .requestedDeliveryDate(LocalDate.of(2021, 1, 1))
            .courier(dk.nuuday.smrbo.model.iris.DeliveryDetails.CourierEnum.POSTNORD)
            .build();

        final var items = List.of(DeliveryItem.builder()
            .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .itemNumber("601575")
            .build());

        return CustomerShipmentRequest.builder()
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .rootReference("4b878638-ac24-4cc1-a9b3-f3cf22345b99")
            .callbackURL("http://localhost:8080/paymentupdates")
            .warehouseId(1)
            .deliveryMethod(DeliveryMethod.HOME_DELIVERY)
            .customerDetails(customerDetails)
            .deliveryDetails(deliveryDetails)
            .deliveryItems(items)
            .quoteNumber("12345678")
            .build();
    }

    public static CustomerShipmentRequest buildClickAndCollectRequest() {
        final var customerDetails = CustomerDetails.builder()
            .email("test@tdc.dk")
            .mobileNumber("22222222")
            .name("Customer Name")
            .build();

        final var items = List.of(DeliveryItem.builder()
            .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .itemNumber("601575")
            .build());

        return CustomerShipmentRequest.builder()
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .rootReference("4b878638-ac24-4cc1-a9b3-f3cf22345b99")
            .quoteNumber("123456")
            .storeId(1)
            .deliveryMethod(DeliveryMethod.STORE_PICKUP)
            .customerDetails(customerDetails)
            .deliveryItems(items)
            .build();
    }

    public static CustomerShipmentRequest buildClickAndCollectDifferentStoreRequest() {
        final var customerDetails = CustomerDetails.builder()
            .email("test@tdc.dk")
            .mobileNumber("22222222")
            .name("Customer Name")
            .build();

        final var items = List.of(DeliveryItem.builder()
            .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .itemNumber("601575")
            .build());

        return CustomerShipmentRequest.builder()
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .rootReference("4b878638-ac24-4cc1-a9b3-f3cf22345b99")
            .callbackURL("http://localhost:8080/paymentupdates")
            .storeId(2)
            .deliveryMethod(DeliveryMethod.STORE_PICKUP)
            .customerDetails(customerDetails)
            .deliveryItems(items)
            .build();
    }

    public static CustomerShipmentRequest buildShipmentRequestFromStoreWrongDeliveryMethod() {
        final var customerDetails = CustomerDetails.builder()
            .email("test@tdc.dk")
            .mobileNumber("22222222")
            .name("Customer Name")
            .build();

        final var items = List.of(DeliveryItem.builder()
            .reference("c0fe39b4-93ee-41c9-996b-ef87a8f5aa94")
            .itemNumber("601575")
            .build());

        return CustomerShipmentRequest.builder()
            .shipmentTrackingId("5371a888-21e2-4ba7-93b5-cff40be694c3")
            .rootReference("4b878638-ac24-4cc1-a9b3-f3cf22345b99")
            .callbackURL("http://localhost:8080/paymentupdates")
            .storeId(1)
            .deliveryMethod(DeliveryMethod.HOME_DELIVERY)
            .customerDetails(customerDetails)
            .deliveryItems(items)
            .build();
    }

    public static String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }

    public void mockIrisOrder() throws IOException {
        stubFor(post(urlEqualTo("/mockIris/v1/order"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/createorder.json"))));
    }

    public void mockDeleteIrisOrder(String reference) throws IOException {
        stubFor(delete(urlEqualTo("/mockIris/v1/order/" + reference))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/cancelorder.json"))));
    }


    public void mockReservation(final String rootReference) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/reservation/" + rootReference))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/reservation.json"))));
    }

    public void mockReservation(final String rootReference, final String file) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/reservation/" + rootReference))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/" + file + ".json"))));
    }

    public static void mockGetStore(Integer storeId) throws IOException {
        stubFor(get(urlEqualTo("/mockStore/v1/store/" + storeId))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/getstore.json"))));
    }

    public static void mockGetItemDetails(String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/item/" + itemNumber + "/details"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/itemdetails/" + itemNumber + ".json"))));
    }

    public static void mockGetItemInventory(String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/item/" + itemNumber + "/inventory"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/inventory/" + itemNumber + ".json"))));
    }

    protected void mockIrisGetProductInfoEan(String ean) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/item/ean/" + ean + "/details"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/itemdetails/" + ean + ".json"))));
    }

    protected void mockAnyFrontendNotification() {
        stubFor(post(urlEqualTo("/mockFrontendNotifierService/send-to-store"))
            .withRequestBody(containing("payload"))
            .withRequestBody(containing("storeId"))
            .withRequestBody(containing("type"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("OK")));
    }

    public static void mockGetAllStore() throws IOException {
        stubFor(get(urlEqualTo("/mockStore/v1/store"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/store_list.json"))));
    }
}
