package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyCreateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyCreateResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyListResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyRemoveResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyType;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyUpdateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyUpdateResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyValue;
import dk.nuuday.smrbo.shipping.repositories.DistributionKeyRepository;
import dk.nuuday.smrbo.shipping.repositories.DistributionKeyValueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.List;

import static dk.nuuday.smrbo.shipping.BaseTest.mockGetAllStore;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
class DistributionKeyControllerTest {
    @Autowired
    private TestRestTemplate template;
    @Autowired
    DistributionKeyRepository distributionKeyRepository;
    @Autowired
    DistributionKeyValueRepository distributionKeyValueRepository;

    @BeforeEach
    void setUp() {
        distributionKeyValueRepository.deleteAll();
        distributionKeyRepository.deleteAll();
    }

    @Test
    @DisplayName("Test create distribution key success case.")
    void createDistributionKey() throws IOException {
        mockGetAllStore();
        var request = DistributionKeyCreateRequest.builder()
            .name("test distribution key")
            .note("note")
            .type(DistributionKeyType.STORE)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        var responseBody = response.getBody();
        assertNotNull(responseBody);
        var distributionKey = responseBody.getDistributionKey();
        assertNotNull(distributionKey);
        assertEquals("test distribution key", distributionKey.getName());
        assertEquals(DistributionKeyType.STORE, distributionKey.getType());
        assertEquals("note", distributionKey.getNote());
        assertEquals(42, distributionKey.getDistributionKeyValues().size());
    }

    @Test
    @DisplayName("Test create duplicate distribution key.")
    void createDuplicateDistributionKey() throws IOException {
        mockGetAllStore();
        var request = DistributionKeyCreateRequest.builder()
            .name("test distribution key")
            .note("note")
            .type(DistributionKeyType.STORE)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    @DisplayName("Test list week distribution key.")
    void listWeekDistributionKey() {
        var request = DistributionKeyCreateRequest.builder()
            .name("iPhone Pro fordeling")
            .note("note")
            .type(DistributionKeyType.WEEK)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        var getResponse = template.getForEntity("/v1/distribution-key?distributionKeyName=iPhone Pro fordeling&keyType=WEEK&page=0&size=10", DistributionKeyListResponse.class);
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());
        var responseBody = getResponse.getBody();
        assertNotNull(responseBody);
        var distributionKeyResponses = responseBody.getDistributionKeyResponses();

        assertNotNull(distributionKeyResponses);
        assertEquals(1, distributionKeyResponses.size());
        var distributionKey = distributionKeyResponses.get(0);
        assertEquals("iPhone Pro fordeling", distributionKey.getName());
        assertEquals(DistributionKeyType.WEEK, distributionKey.getType());
        assertEquals("note", distributionKey.getNote());
        assertEquals(7, distributionKey.getDistributionKeyValues().size());
    }

    @Test
    @DisplayName("Test list distribution key by Id.")
    void listDistributionKeyById() {
        var request = DistributionKeyCreateRequest.builder()
            .name("iPhone Pro fordeling")
            .note("note")
            .type(DistributionKeyType.WEEK)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        var id = response.getBody().getDistributionKey().getId();
        var getResponse = template.getForEntity("/v1/distribution-key/" + id, DistributionKeyListResponse.class);
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());
        var responseBody = getResponse.getBody();
        assertNotNull(responseBody);
        var distributionKeyResponses = responseBody.getDistributionKeyResponses();

        assertNotNull(distributionKeyResponses);
        assertEquals(1, distributionKeyResponses.size());
        var distributionKey = distributionKeyResponses.get(0);
        assertEquals("iPhone Pro fordeling", distributionKey.getName());
        assertEquals(DistributionKeyType.WEEK, distributionKey.getType());
        assertEquals("note", distributionKey.getNote());
        assertEquals(7, distributionKey.getDistributionKeyValues().size());
    }

    @Test
    @DisplayName("Test list store distribution key.")
    void listStoreDistributionKey() throws IOException {
        mockGetAllStore();
        var request = DistributionKeyCreateRequest.builder()
            .name("iPhone Pro fordeling")
            .note("note")
            .type(DistributionKeyType.STORE)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        var getResponse = template.getForEntity("/v1/distribution-key?distributionKeyName=iPhone Pro fordeling&keyType=STORE&page=0&size=10", DistributionKeyListResponse.class);
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());
        var responseBody = getResponse.getBody();
        assertNotNull(responseBody);
        var distributionKeyResponses = responseBody.getDistributionKeyResponses();

        assertNotNull(distributionKeyResponses);
        assertEquals(1, distributionKeyResponses.size());
        var distributionKey = distributionKeyResponses.get(0);
        assertEquals("iPhone Pro fordeling", distributionKey.getName());
        assertEquals(DistributionKeyType.STORE, distributionKey.getType());
        assertEquals("note", distributionKey.getNote());
        assertEquals(42, distributionKey.getDistributionKeyValues().size());
    }

    @Test
    @DisplayName("Test list distribution key free text of name.")
    void listDistributionKeyFreeText() throws IOException {
        mockGetAllStore();
        var request = DistributionKeyCreateRequest.builder()
            .name("iPhone Pro fordeling")
            .note("note")
            .type(DistributionKeyType.STORE)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        request = DistributionKeyCreateRequest.builder()
            .name("iPhone16 Pro fordeling")
            .note("note1")
            .type(DistributionKeyType.STORE)
            .build();
        response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        var getResponse = template.getForEntity("/v1/distribution-key?distributionKeyName=iPhone&keyType=STORE&page=0&size=10", DistributionKeyListResponse.class);
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());
        var responseBody = getResponse.getBody();
        assertNotNull(responseBody);
        var distributionKeyResponses = responseBody.getDistributionKeyResponses();

        assertNotNull(distributionKeyResponses);
        assertEquals(2, distributionKeyResponses.size());
    }

    @Test
    @DisplayName("Test delete store distribution key.")
    void deleteDistributionKey() throws IOException {
        mockGetAllStore();
        var request = DistributionKeyCreateRequest.builder()
            .name("iPhone Pro fordeling")
            .note("note")
            .type(DistributionKeyType.STORE)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        var getResponse = template.getForEntity("/v1/distribution-key?distributionKeyName=iPhone Pro fordeling&keyType=STORE&page=0&size=10", DistributionKeyListResponse.class);
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());
        var responseBody = getResponse.getBody();
        assertNotNull(responseBody);
        var distributionKeyResponses = responseBody.getDistributionKeyResponses();

        assertNotNull(distributionKeyResponses);
        assertEquals(1, distributionKeyResponses.size());
        var distributionKey = distributionKeyResponses.get(0);
        var id = distributionKey.getId();
        var deleteResponse = template.exchange("/v1/distribution-key/" + id, HttpMethod.DELETE, null, DistributionKeyRemoveResponse.class);
        assertEquals(HttpStatus.OK, deleteResponse.getStatusCode());
        var deleteResponseBody = deleteResponse.getBody();
        assertNotNull(deleteResponseBody);
        assertEquals("Distribution key removed.", deleteResponseBody.getMessage());
    }

    @Test
    @DisplayName("Test update week distribution key.")
    void updateDistributionKeySuccessCase() {
        var request = DistributionKeyCreateRequest.builder()
            .name("iPhone Pro fordeling")
            .note("note")
            .type(DistributionKeyType.WEEK)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        var updateRequest = DistributionKeyUpdateRequest.builder()
            .distributionKeyValues(List.of(DistributionKeyValue.builder().key(DayOfWeek.MONDAY.toString()).value(BigDecimal.valueOf(10)).build()))
            .build();
        var httpRequest = new HttpEntity<>(updateRequest);
        assertNotNull(response.getBody());
        var id = response.getBody().getDistributionKey().getId();

        var getResponse = template.exchange("/v1/distribution-key/" + id, HttpMethod.PUT, httpRequest, DistributionKeyUpdateResponse.class);

        var responseBody = getResponse.getBody();
        assertNotNull(responseBody);
        assertEquals("Distribution key updated.", responseBody.getMessage());
        var distributionKeyResponses = responseBody.getDistributionKey();
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());

        assertNotNull(distributionKeyResponses);
        assertEquals("iPhone Pro fordeling", distributionKeyResponses.getName());
        assertEquals(DistributionKeyType.WEEK, distributionKeyResponses.getType());
        assertEquals("note", distributionKeyResponses.getNote());
        assertEquals(7, distributionKeyResponses.getDistributionKeyValues().size());
        var keyValue = distributionKeyResponses.getDistributionKeyValues().stream().filter(distributionKeyValue -> distributionKeyValue.getKey().equals(DayOfWeek.MONDAY.toString())).findFirst().orElseThrow();
        assertEquals(10, keyValue.getValue().intValue());
    }

    @Test
    @DisplayName("Test update week distribution key.")
    void updateDistributionKeyWrongKeyType() {
        var request = DistributionKeyCreateRequest.builder()
            .name("iPhone Pro fordeling")
            .note("note")
            .type(DistributionKeyType.WEEK)
            .build();
        var response = template.postForEntity("/v1/distribution-key", request, DistributionKeyCreateResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        var updateRequest = DistributionKeyUpdateRequest.builder()
            .distributionKeyValues(List.of(DistributionKeyValue.builder().key("7878").value(BigDecimal.valueOf(10)).build()))
            .build();

        var httpRequest = new HttpEntity<>(updateRequest);
        assertNotNull(response.getBody());
        var id = response.getBody().getDistributionKey().getId();
        var getResponse = template.exchange("/v1/distribution-key/" + id, HttpMethod.PUT, httpRequest, DistributionKeyUpdateResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, getResponse.getStatusCode());
    }


    @Test
    @DisplayName("Test delete wrong distribution key.")
    void deleteWrongDistributionKey() throws IOException {
        var deleteResponse = template.exchange("/v1/distribution-key/1", HttpMethod.DELETE, null, DistributionKeyRemoveResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, deleteResponse.getStatusCode());
    }

}
