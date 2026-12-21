package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.BaseTest;
import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.entities.BasketItem;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyCreateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyType;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyUpdateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderCreateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderListResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderStatus;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderUpdateRequest;
import dk.nuuday.smrbo.shipping.repositories.DistributionKeyRepository;
import dk.nuuday.smrbo.shipping.repositories.DistributionKeyValueRepository;
import dk.nuuday.smrbo.shipping.repositories.DistributionOrderRepository;
import dk.nuuday.smrbo.shipping.services.BasketService;
import dk.nuuday.smrbo.shipping.services.DistributionKeyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.test.annotation.DirtiesContext;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.PUT;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@DirtiesContext
class DistributionOrderControllerTest extends BaseTest {

    @Autowired
    private TestRestTemplate template;

    @Autowired
    private DistributionKeyService distributionKeyService;

    @Autowired
    private BasketService basketService;

    @Autowired
    private DistributionKeyRepository distributionKeyRepository;

    @Autowired
    private DistributionKeyValueRepository distributionKeyValueRepository;

    @Autowired
    private DistributionOrderRepository distributionOrderRepository;

    @BeforeEach
    public void cleanup() {
        distributionOrderRepository.deleteAll();
        distributionKeyValueRepository.deleteAll();
        distributionKeyRepository.deleteAll();
    }

    @Test
    @DisplayName("Get empty distribution orders list")
    void getEmptyDistributionOrdersList() {

        var response = template.getForEntity("/v1/distribution-order?page=0&size=10&itemGroupId=XX01", DistributionOrderListResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        assertThat(response.getBody().getDistributionOrders()).isEmpty();
    }

    @Test
    @DisplayName("Create distribution order")
    void createDistributionOrder() throws IOException, InputErrorException {

        mockGetItemInventory("600679");
        mockMinimumStockLevels();
        mockGetItemDetails("600679");
        mockGetAllStore();

        var distributionKey = distributionKeyService.createDistributionKey(DistributionKeyCreateRequest.builder()
            .name("Test key")
            .type(DistributionKeyType.STORE)
            .build(), null);

        var updateRequest = new DistributionKeyUpdateRequest();
        BeanUtils.copyProperties(distributionKey.getDistributionKey(), updateRequest);
        updateRequest.getDistributionKeyValues().stream().filter(it -> it.getKey().equals("7859"))
            .findFirst()
            .ifPresent(distributionKeyValue -> distributionKeyValue.setValue(BigDecimal.valueOf(48)));

        updateRequest.getDistributionKeyValues().stream().filter(it -> it.getKey().equals("7863"))
            .findFirst()
            .ifPresent(distributionKeyValue -> distributionKeyValue.setValue(BigDecimal.valueOf(49)));

        updateRequest.getDistributionKeyValues().stream().filter(it -> it.getKey().equals("7866"))
            .findFirst()
            .ifPresent(distributionKeyValue -> distributionKeyValue.setValue(BigDecimal.valueOf(3)));

        distributionKeyService.updateDistributionKey(distributionKey.getDistributionKey().getId(), updateRequest, null);

        var createRequest = DistributionOrderCreateRequest.builder()
            .itemNumber("600679")
            .orderDate(LocalDate.now())
            .quantity(205)
            .deductSellableStock(false)
            .distributionKeyId(distributionKey.getDistributionKey().getId())
            .build();

        var response = template.postForEntity("/v1/distribution-order", createRequest, DistributionOrderResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Created distribution order");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var distributionOrder = response.getBody().getDistributionOrder();
        assertThat(distributionOrder).isNotNull();
        assertThat(distributionOrder.getId()).isNotNull();
        assertThat(distributionOrder.getItemNumber()).isEqualTo("600679");
        assertThat(distributionOrder.getItemDescription()).isEqualTo("iPhone 12 64GB Red");
        assertThat(distributionOrder.getItemGroupId()).isEqualTo("RA09");
        assertThat(distributionOrder.getQuantity()).isEqualTo(205);
        assertThat(distributionOrder.getStatus()).isEqualTo(DistributionOrderStatus.OPEN);
        assertThat(distributionOrder.getRequestedDeliveryDate()).isNull();
        assertThat(distributionOrder.getOrderDate()).isEqualTo(LocalDate.now());
        assertThat(distributionOrder.isDeductSellableStock()).isFalse();
        assertThat(distributionOrder.getCreatedAt()).isNotNull();
        assertThat(distributionOrder.getCreatedBy()).isEqualTo("system");
        assertThat(distributionOrder.getUpdatedAt()).isNotNull();
        assertThat(distributionOrder.getUpdatedBy()).isEqualTo("system");

        var storeValues = distributionOrder.getStoreValues();
        assertThat(storeValues).isNotNull();

        var lyngbyStore = storeValues.stream().filter(it -> it.getStoreId() == 7859).findFirst().orElseThrow();
        assertThat(lyngbyStore.getStoreName()).isEqualTo("YouSee Lyngby");
        assertThat(lyngbyStore.getDistributionValue()).isEqualTo(BigDecimal.valueOf(48));
        assertThat(lyngbyStore.getDistributionQuantity()).isEqualTo(99);

        var ballerupStore = storeValues.stream().filter(it -> it.getStoreId() == 7863).findFirst().orElseThrow();
        assertThat(ballerupStore.getStoreName()).isEqualTo("YouSee Ballerup Centret");
        assertThat(ballerupStore.getDistributionValue()).isEqualTo(BigDecimal.valueOf(49));
        assertThat(ballerupStore.getDistributionQuantity()).isEqualTo(101);

        var wavesStore = storeValues.stream().filter(it -> it.getStoreId() == 7866).findFirst().orElseThrow();
        assertThat(wavesStore.getStoreName()).isEqualTo("YouSee Waves");
        assertThat(wavesStore.getDistributionValue()).isEqualTo(BigDecimal.valueOf(3));
        assertThat(wavesStore.getDistributionQuantity()).isEqualTo(6);

        var updateOrderRequest = DistributionOrderUpdateRequest.builder()
            .quantity(331)
            .orderDate(LocalDate.now())
            .build();

        response = template.exchange("/v1/distribution-order/" + distributionOrder.getId(), PUT, new HttpEntity<>(updateOrderRequest), DistributionOrderResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Updated distribution order");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);
        distributionOrder = response.getBody().getDistributionOrder();
        assertThat(distributionOrder).isNotNull();
        storeValues = distributionOrder.getStoreValues();
        assertThat(storeValues).isNotNull();

        lyngbyStore = storeValues.stream().filter(it -> it.getStoreId() == 7859).findFirst().orElseThrow();
        assertThat(lyngbyStore.getStoreName()).isEqualTo("YouSee Lyngby");
        assertThat(lyngbyStore.getDistributionValue()).isEqualTo(BigDecimal.valueOf(48));
        assertThat(lyngbyStore.getDistributionQuantity()).isEqualTo(159);

        ballerupStore = storeValues.stream().filter(it -> it.getStoreId() == 7863).findFirst().orElseThrow();
        assertThat(ballerupStore.getStoreName()).isEqualTo("YouSee Ballerup Centret");
        assertThat(ballerupStore.getDistributionValue()).isEqualTo(BigDecimal.valueOf(49));
        assertThat(ballerupStore.getDistributionQuantity()).isEqualTo(162);

        wavesStore = storeValues.stream().filter(it -> it.getStoreId() == 7866).findFirst().orElseThrow();
        assertThat(wavesStore.getStoreName()).isEqualTo("YouSee Waves");
        assertThat(wavesStore.getDistributionValue()).isEqualTo(BigDecimal.valueOf(3));
        assertThat(wavesStore.getDistributionQuantity()).isEqualTo(10);

        // Delete the order again
        var deleteResponse = template.exchange("/v1/distribution-order/" + distributionOrder.getId(), DELETE, null, DistributionOrderResponse.class);
        assertThat(deleteResponse).isNotNull();
        assertThat(deleteResponse.getBody()).isNotNull();
        assertThat(deleteResponse.getBody().getMessage()).isEqualTo("Deleted distribution order");
        assertThat(deleteResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);
    }

    @Test
    @DisplayName("Create and execute distribution order")
    void createAndExecuteDistributionOrder() throws IOException, InputErrorException {

        mockGetItemInventory("600679");
        mockMinimumStockLevels();
        mockGetItemDetails("600679");
        mockGetAllStore();
        mockGetStore(7859);

        var distributionKey = distributionKeyService.createDistributionKey(DistributionKeyCreateRequest.builder()
            .name("Test key")
            .type(DistributionKeyType.STORE)
            .build(), null);

        var updateRequest = new DistributionKeyUpdateRequest();
        BeanUtils.copyProperties(distributionKey.getDistributionKey(), updateRequest);
        updateRequest.getDistributionKeyValues().stream().filter(it -> it.getKey().equals("7859"))
            .findFirst()
            .ifPresent(distributionKeyValue -> distributionKeyValue.setValue(BigDecimal.valueOf(50)));

        updateRequest.getDistributionKeyValues().stream().filter(it -> it.getKey().equals("7863"))
            .findFirst()
            .ifPresent(distributionKeyValue -> distributionKeyValue.setValue(BigDecimal.valueOf(50)));

        distributionKeyService.updateDistributionKey(distributionKey.getDistributionKey().getId(), updateRequest, null);

        var createRequest = DistributionOrderCreateRequest.builder()
            .itemNumber("600679")
            .orderDate(LocalDate.now())
            .quantity(200)
            .deductSellableStock(false)
            .distributionKeyId(distributionKey.getDistributionKey().getId())
            .build();

        var response = template.postForEntity("/v1/distribution-order", createRequest, DistributionOrderResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("Created distribution order");
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var distributionOrder = template.getForEntity("/v1/distribution-order/" + response.getBody().getDistributionOrder().getId(), DistributionOrderResponse.class);
        assertThat(distributionOrder).isNotNull();
        assertThat(distributionOrder.getBody()).isNotNull();
        assertThat(distributionOrder.getBody().getMessage()).isEqualTo("Returning distribution order");
        assertThat(distributionOrder.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var jobResponse = template.postForEntity("/v1/jobs/execute-distribution-orders", null, Void.class);
        assertThat(jobResponse).isNotNull();
        assertThat(jobResponse.getStatusCode()).isEqualTo(HttpStatus.OK);


        var basket = basketService.getCurrentBasket(7859);
        assertThat(basket).isNotNull();
        Optional<BasketItem> basketItem = basket.getItems().stream().filter(it -> it.getItemNumber().equals("600679")).findFirst();
        assertThat(basketItem).isPresent();
        assertThat(basketItem.get().getQuantity()).isEqualTo(100);

    }

    void mockMinimumStockLevels() throws IOException {
        stubFor(get(urlMatching("/mockStock/v1/automatic-replenishment.*"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/minimumstock.json"))));
    }
}
