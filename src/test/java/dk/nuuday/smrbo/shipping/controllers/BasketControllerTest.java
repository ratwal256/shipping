package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.BaseTest;
import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.model.basket.BasketResponse;
import dk.nuuday.smrbo.shipping.model.basket.BasketStatus;
import dk.nuuday.smrbo.shipping.repositories.BasketItemRepository;
import dk.nuuday.smrbo.shipping.repositories.BasketRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpMethod;

import java.io.IOException;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class BasketControllerTest extends BaseTest {

    @Autowired
    private TestRestTemplate template;

    @Autowired
    private BasketRepository basketRepository;

    @Autowired
    private BasketItemRepository basketItemRepository;

    @AfterEach
    void cleanupAfterTest() {
        basketItemRepository.deleteAll();
        basketRepository.deleteAll();
    }

    @Test
    @DisplayName("Get a new empty basket")
    void createNewEmptyBasket() throws IOException {

        mockGetStore(8888);

        var response = template.getForEntity("/v1/basket/8888", BasketResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var basket = response.getBody().getBasket();

        assertThat(basket.getStoreId()).isEqualTo(8888);
        assertThat(basket.getItems()).isEmpty();
        assertThat(basket.getStatus()).isEqualTo(BasketStatus.OPEN);
        assertThat(basket.getOrderTime().getHour()).isEqualTo(21);
    }

    @Test
    @DisplayName("Add, update and delete from a basket")
    void performCrudOnBasket() throws IOException {

        mockGetStore(1234);

        var response = template.getForEntity("/v1/basket/1234", BasketResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var basket = response.getBody().getBasket();

        assertThat(basket.getStoreId()).isEqualTo(1234);
        assertThat(basket.getItems()).isEmpty();
        assertThat(basket.getStatus()).isEqualTo(BasketStatus.OPEN);
        assertThat(basket.getOrderTime().getHour()).isEqualTo(21);

        mockGetItemDetails("601575");

        var addResponse = template.exchange("/v1/basket/1234/601575?quantity=2", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(addResponse).isNotNull();
        assertThat(addResponse.getBody()).isNotNull();
        assertThat(addResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var basketWithAdd = addResponse.getBody().getBasket();

        assertThat(basketWithAdd.getStoreId()).isEqualTo(1234);
        assertThat(basketWithAdd.getItems()).hasSize(1);
        var addedBasketItem = basketWithAdd.getItems().get(0);
        assertThat(addedBasketItem.getItemNumber()).isEqualTo("601575");
        assertThat(addedBasketItem.getQuantity().getManual()).isEqualTo(2);
        assertThat(addedBasketItem.getDescription()).isEqualTo("iPhone 13 128GB Midnat");
        assertThat(addedBasketItem.getEan()).isEqualTo("194252707203");

        var updateResponse = template.exchange("/v1/basket/1234/601575?quantity=10", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(updateResponse).isNotNull();
        assertThat(updateResponse.getBody()).isNotNull();
        assertThat(updateResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var basketWithUpdate = updateResponse.getBody().getBasket();

        assertThat(basketWithUpdate.getStoreId()).isEqualTo(1234);
        assertThat(basketWithUpdate.getItems()).hasSize(1);
        var updatedBasketItem = basketWithUpdate.getItems().get(0);
        assertThat(updatedBasketItem.getItemNumber()).isEqualTo("601575");
        assertThat(updatedBasketItem.getQuantity().getManual()).isEqualTo(10);
        assertThat(updatedBasketItem.getDescription()).isEqualTo("iPhone 13 128GB Midnat");
        assertThat(updatedBasketItem.getEan()).isEqualTo("194252707203");
        assertThat(updatedBasketItem.isManualReplenishmentAllowed()).isTrue();


        assertThat(basketWithUpdate.getTotalItemCount()).isEqualTo(10);

        var deletedResponse = template.exchange("/v1/basket/1234/601575?quantity=0", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(deletedResponse).isNotNull();
        assertThat(deletedResponse.getBody()).isNotNull();
        assertThat(deletedResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var basketWithDelete = deletedResponse.getBody().getBasket();

        assertThat(basketWithDelete.getStoreId()).isEqualTo(1234);
        assertThat(basketWithDelete.getItems()).isEmpty();
    }

    @Test
    @DisplayName("Create store order")
    void createStoreOrder() throws IOException {

        mockGetStore(1234);

        mockGetItemDetails("601575");

        var addResponse = template.exchange("/v1/basket/1234/601575?quantity=1", HttpMethod.PUT, null, BasketResponse.class);
        assertThat(addResponse).isNotNull();
        assertThat(addResponse.getBody()).isNotNull();
        assertThat(addResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        stubFor(post(urlEqualTo("/mockIris/v1/order"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/ordersent.json"))));

        template.exchange("/v1/jobs/convert-baskets-to-orders?force=true", HttpMethod.POST, null, String.class);

    }
}
