package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.model.shipment.address.DeliveryNote;
import dk.nuuday.smrbo.shipping.model.shipment.address.ShipmentAddressRequest;
import dk.nuuday.smrbo.shipping.model.shipment.address.ShipmentAddressResponse;
import dk.nuuday.smrbo.shipping.model.shipment.address.UpdateShipmentAddressRequest;
import dk.nuuday.smrbo.shipping.repositories.ShipmentAddressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import static dk.nuuday.smrbo.model.stock.UpdateSerialItemRequest.EventEnum.ITEM_RETURNED_TO_SUPPLIER;
import static dk.nuuday.smrbo.model.stock.UpdateSerialItemRequest.EventEnum.ITEM_SENT_TO_REPAIR_CENTER;
import static dk.nuuday.smrbo.model.stock.UpdateSerialItemRequest.EventEnum.MANUAL_CHANGE_EVENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class ShipmentAddressControllerTest {
    @Autowired
    private TestRestTemplate template;

    @Autowired
    private ShipmentAddressRepository repository;

    @BeforeEach
    void cleanup() {
        repository.deleteAll();
    }

    @Test
    void createShipmentStore() {
        var request = ShipmentAddressRequest.builder()
            .aoId(1122)
            .description("test description")
            .address1("address1")
            .address2("address2")
            .city("city")
            .postal("2500")
            .phone("11 22 33 44")
            .email("aa@bb.com")
            .name("TestShipmentStore")
            .deliveryNote(DeliveryNote.DOA)
            .event(ITEM_RETURNED_TO_SUPPLIER)
            .build();
        var responseEntity = template.postForEntity("/v1/shipment-address", request, ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getMessage()).isEqualTo("Shipment address created.");
        assertThat(responseEntity.getBody().getResult()).isEqualTo(Result.SUCCESS);
        var shipmentStores = responseEntity.getBody().getShipmentStores();
        assertThat(shipmentStores).hasSize(1);
        var shipmentStore = shipmentStores.get(0);

        assertThat(shipmentStore.getId()).isNotNull();
        assertThat(shipmentStore.getAoId()).isEqualTo(1122);
        assertThat(shipmentStore.getDeliveryNote()).isEqualTo(DeliveryNote.DOA);
        assertThat(shipmentStore.getEvent()).isEqualTo(ITEM_RETURNED_TO_SUPPLIER);
        assertThat(shipmentStore.getDescription()).isEqualTo("test description");
        assertThat(shipmentStore.getAddress1()).isEqualTo("address1");
        assertThat(shipmentStore.getAddress2()).isEqualTo("address2");
        assertThat(shipmentStore.getCity()).isEqualTo("city");
        assertThat(shipmentStore.getPostal()).isEqualTo("2500");
        assertThat(shipmentStore.getPhone()).isEqualTo("11 22 33 44");
        assertThat(shipmentStore.getEmail()).isEqualTo("aa@bb.com");
        assertThat(shipmentStore.getName()).isEqualTo("TestShipmentStore");
        assertThat(shipmentStore.getCreatedBy()).isNotNull();
        assertThat(shipmentStore.getUpdatedBy()).isNotNull();
        assertThat(shipmentStore.getCreatedAt()).isNotNull();
        assertThat(shipmentStore.getUpdatedAt()).isNotNull();
    }

    @Test
    void updateShipmentStore() {
        var request = ShipmentAddressRequest.builder()
            .aoId(1122)
            .description("test description")
            .address1("address1")
            .address2("address2")
            .city("city")
            .postal("2500")
            .phone("11 22 33 44")
            .email("aa@bb.com")
            .name("TestShipmentStore")
            .deliveryNote(DeliveryNote.REPAIR)
            .event(ITEM_RETURNED_TO_SUPPLIER)
            .build();
        var responseEntity = template.postForEntity("/v1/shipment-address", request, ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getMessage()).isEqualTo("Shipment address created.");
        var shipmentStores = responseEntity.getBody().getShipmentStores();
        assertThat(shipmentStores).hasSize(1);
        var shipmentStore = shipmentStores.get(0);
        assertThat(shipmentStore.getAoId()).isEqualTo(1122);

        var updateRequest = UpdateShipmentAddressRequest.builder()
            .city("city2")
            .email("bb@aa.com")
            .deliveryNote(DeliveryNote.DOA)
            .event(ITEM_SENT_TO_REPAIR_CENTER)
            .build();

        responseEntity = template.exchange("/v1/shipment-address/" + shipmentStore.getId(), HttpMethod.PUT, new HttpEntity<>(updateRequest), ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getMessage()).isEqualTo("Shipment address updated.");
        assertThat(responseEntity.getBody().getResult()).isEqualTo(Result.SUCCESS);
        shipmentStores = responseEntity.getBody().getShipmentStores();
        assertThat(shipmentStores).hasSize(1);
        shipmentStore = shipmentStores.get(0);
        assertThat(shipmentStore.getCity()).isEqualTo("city2");
        assertThat(shipmentStore.getEmail()).isEqualTo("bb@aa.com");
        assertThat(shipmentStore.getDeliveryNote()).isEqualTo(DeliveryNote.DOA);
        assertThat(shipmentStore.getEvent()).isEqualTo(ITEM_SENT_TO_REPAIR_CENTER);
        assertThat(shipmentStore.getCreatedBy()).isNotNull();
        assertThat(shipmentStore.getUpdatedBy()).isNotNull();
        assertThat(shipmentStore.getCreatedAt()).isNotNull();
        assertThat(shipmentStore.getUpdatedAt()).isNotNull();
    }

    @Test
    void deleteStore() {
        var request = ShipmentAddressRequest.builder()
            .aoId(1122)
            .description("test description")
            .address1("address1")
            .address2("address2")
            .city("city")
            .postal("2500")
            .phone("11 22 33 44")
            .email("aa@bb.com")
            .name("TestShipmentStore")
            .deliveryNote(DeliveryNote.REPAIR)
            .event(ITEM_RETURNED_TO_SUPPLIER)
            .build();
        var responseEntity = template.postForEntity("/v1/shipment-address", request, ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getMessage()).isEqualTo("Shipment address created.");
        var shipmentStores = responseEntity.getBody().getShipmentStores();
        assertThat(shipmentStores).hasSize(1);
        var shipmentStore = shipmentStores.get(0);
        assertThat(shipmentStore.getAoId()).isEqualTo(1122);

        responseEntity = template.exchange("/v1/shipment-address/" + shipmentStore.getId(), HttpMethod.DELETE, null, ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getMessage()).isEqualTo("Shipment address deleted.");
        assertThat(responseEntity.getBody().getResult()).isEqualTo(Result.SUCCESS);
        shipmentStores = responseEntity.getBody().getShipmentStores();
        assertThat(shipmentStores).isEmpty();
    }

    @Test
    void getAllShipmentStores() {
        var request1 = ShipmentAddressRequest.builder()
            .aoId(1122)
            .description("test description")
            .address1("address1")
            .address2("address2")
            .city("city")
            .postal("2500")
            .phone("11 22 33 44")
            .email("aa@bb.com")
            .name("TestShipmentStore")
            .deliveryNote(DeliveryNote.REPAIR)
            .event(ITEM_RETURNED_TO_SUPPLIER)
            .build();
        var responseEntity = template.postForEntity("/v1/shipment-address", request1, ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getMessage()).isEqualTo("Shipment address created.");
        var request2 = ShipmentAddressRequest.builder()
            .aoId(112233)
            .description("test description")
            .address1("address1")
            .address2("address2")
            .city("city")
            .postal("2500")
            .phone("11 22 33 44")
            .email("aa@bb.com")
            .name("TestShipmentStore")
            .deliveryNote(DeliveryNote.REPAIR)
            .event(MANUAL_CHANGE_EVENT)
            .build();
        responseEntity = template.postForEntity("/v1/shipment-address", request2, ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getMessage()).isEqualTo("Shipment address created.");
        responseEntity = template.getForEntity("/v1/shipment-address", ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getResult()).isEqualTo(Result.SUCCESS);
        var shipmentStores = responseEntity.getBody().getShipmentStores();
        assertThat(shipmentStores).hasSize(2);
    }

    @Test
    void findShipmentStore() {
        var request1 = ShipmentAddressRequest.builder()
            .aoId(1122)
            .description("test description")
            .address1("address1")
            .address2("address2")
            .city("city")
            .postal("2500")
            .phone("11 22 33 44")
            .email("aa@bb.com")
            .name("TestShipmentStore")
            .deliveryNote(DeliveryNote.REPAIR)
            .event(MANUAL_CHANGE_EVENT)
            .build();
        var responseEntity = template.postForEntity("/v1/shipment-address", request1, ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getMessage()).isEqualTo("Shipment address created.");
        var shipmentStores = responseEntity.getBody().getShipmentStores();
        assertThat(shipmentStores).hasSize(1);
        var shipmentStore = shipmentStores.get(0);

        responseEntity = template.getForEntity("/v1/shipment-address/" + shipmentStore.getId(), ShipmentAddressResponse.class);
        assertNotNull(responseEntity);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getResult()).isEqualTo(Result.SUCCESS);
        shipmentStores = responseEntity.getBody().getShipmentStores();
        assertThat(shipmentStores).hasSize(1);
        shipmentStore = shipmentStores.get(0);
        assertThat(shipmentStore.getAoId()).isEqualTo(1122);
        assertThat(shipmentStore.getDeliveryNote()).isEqualTo(DeliveryNote.REPAIR);
        assertThat(shipmentStore.getDescription()).isEqualTo("test description");
        assertThat(shipmentStore.getAddress1()).isEqualTo("address1");
        assertThat(shipmentStore.getAddress2()).isEqualTo("address2");
        assertThat(shipmentStore.getCity()).isEqualTo("city");
        assertThat(shipmentStore.getPostal()).isEqualTo("2500");
        assertThat(shipmentStore.getPhone()).isEqualTo("11 22 33 44");
        assertThat(shipmentStore.getEmail()).isEqualTo("aa@bb.com");
        assertThat(shipmentStore.getName()).isEqualTo("TestShipmentStore");
        assertThat(shipmentStore.getCreatedBy()).isNotNull();
        assertThat(shipmentStore.getUpdatedBy()).isNotNull();
        assertThat(shipmentStore.getCreatedAt()).isNotNull();
        assertThat(shipmentStore.getUpdatedAt()).isNotNull();
    }
}
