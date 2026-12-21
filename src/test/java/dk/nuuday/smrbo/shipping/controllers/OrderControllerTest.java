package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.BaseTest;
import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.entities.Basket;
import dk.nuuday.smrbo.shipping.entities.BasketItem;
import dk.nuuday.smrbo.shipping.model.basket.BasketStatus;
import dk.nuuday.smrbo.shipping.model.ordering.OrderViewResponse;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipment;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentItem;
import dk.nuuday.smrbo.shipping.services.BasketService;
import dk.nuuday.smrbo.shipping.services.StoreShipmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.test.annotation.DirtiesContext;

import java.io.IOException;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@DirtiesContext
class OrderControllerTest extends BaseTest {

    @Autowired
    private TestRestTemplate template;

    @MockBean
    private BasketService basketService;

    @MockBean
    private StoreShipmentService storeShipmentService;

    @Test
    void testGetOrdersByStoreId() throws IOException, InputErrorException {

        mockStockItemDetails("7959");
        mockMinimumStockLevels();

        var basket = new Basket();
        basket.setStoreId(7959);
        basket.setStatus(BasketStatus.OPEN);

        var basketItem = new BasketItem();
        basketItem.setBasket(basket);
        basketItem.setItemNumber("602152");
        basketItem.setQuantity(5);
        basketItem.setUpdatedBy("system");

        basket.setItems(List.of(basketItem));

        when(basketService.getCurrentBasket(7959)).thenReturn(basket);

        var storeShipmentItem = new StoreShipmentItem();
        storeShipmentItem.setItemNumber("602152");
        storeShipmentItem.setExpectedQuantity(1);
        storeShipmentItem.setDescription("Test");

        var storeShipment = new StoreShipment();
        storeShipment.setStoreId(7959);
        storeShipment.setItems(List.of(storeShipmentItem,storeShipmentItem,storeShipmentItem,storeShipmentItem,storeShipmentItem));

        when(storeShipmentService.getStoreShipments(null, 7959)).thenReturn(List.of(storeShipment));

        var response = template.getForEntity("/v1/order/7959?page=0&pageSize=10&sortBy=description&sortDirection=ASC", OrderViewResponse.class);
        assertThat(response).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getResult()).isEqualTo(Result.SUCCESS);

        assertThat(response.getBody().getOrderCard()).isNotNull();
        assertThat(response.getBody().getOrderCard()).hasSize(100);
        assertThat(response.getBody().getOrderCard().get(0).getMinimumStockLevel()).isZero();
    }

    void mockStockItemDetails(String storeId) throws IOException {
        stubFor(get(urlEqualTo("/mockStock/v1/items/assortment?storeId=7959&page=0&size=10&sortBy=description&sortDirection=ASC"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                        .withBody(getResponse("src/test/resources/responses/stock-item-details.json"))));
    }

    void mockMinimumStockLevels() throws IOException {
        stubFor(get(urlMatching("/mockStock/v1/automatic-replenishment.*"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/minimumstock.json"))));
    }
}
