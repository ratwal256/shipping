package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.model.stock.Inventory;
import dk.nuuday.smrbo.model.stock.ItemDetails;
import dk.nuuday.smrbo.model.stock.ItemInventoryResponse;
import dk.nuuday.smrbo.model.stock.MinimumStockLevel;
import dk.nuuday.smrbo.model.stock.StoreItem;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.EnableTestcontainers;
import dk.nuuday.smrbo.shipping.model.basket.BasketOverview;
import dk.nuuday.smrbo.shipping.model.basket.BasketOverviewItem;
import dk.nuuday.smrbo.shipping.model.basket.ItemQuantity;
import dk.nuuday.smrbo.shipping.model.ordering.OrderCard;
import dk.nuuday.smrbo.shipping.model.ordering.OrderViewResponse;
import dk.nuuday.smrbo.shipping.model.shipment.store.ItemEnRoute;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemShipmentRepository;
import dk.nuuday.smrbo.shipping.services.BasketService;
import dk.nuuday.smrbo.shipping.services.StoreOrderService;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import dk.nuuday.smrbo.stock.ItemApi;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@DirtiesContext
class OrderViewControllerTest {

    private OrderViewController controller;
    private Tracer tracer;
    private ItemApi itemApi;
    private BasketService basketService;
    private StockServiceFacade stockServiceFacade;
    private StoreOrderItemShipmentRepository storeOrderItemShipmentRepository;
    private StoreOrderService storeOrderService;

    @BeforeEach
    void setUp() {
        tracer = mock(Tracer.class);
        itemApi = mock(ItemApi.class);
        basketService = mock(BasketService.class);
        stockServiceFacade = mock(StockServiceFacade.class);
        storeOrderItemShipmentRepository = mock(StoreOrderItemShipmentRepository.class);
        storeOrderService = mock(StoreOrderService.class);

        controller = new OrderViewController(tracer, itemApi, basketService, stockServiceFacade,
            storeOrderItemShipmentRepository, storeOrderService);
    }

    private Inventory createInventory(int storeId, String itemNumber, String description, boolean manualReplenishment, int inStockCount) {
        Inventory inventory = new Inventory();
        ItemDetails itemDetails = new ItemDetails();
        itemDetails.setItemNumber(itemNumber);
        itemDetails.setDescription(description);
        itemDetails.setManualReplenishmentAllowed(manualReplenishment);
        inventory.setItemDetails(itemDetails);

        StoreItem storeItem = mock(StoreItem.class);
        inventory.setStoreItems(Map.of(
            String.valueOf(storeId),
            Map.of("someKey",
                java.util.stream.Stream.generate(() -> storeItem)
                    .limit(inStockCount)
                    .toList()
            )
        ));

        return inventory;
    }

    @Test
    void testGetStockQuantityDetails() throws Exception {
        int storeId = 7859;
        String itemGroupId = "RA09";
        String searchInput = "iphone 14";
        String sortBy = "description";
        Sort.Direction sortDirection = Sort.Direction.ASC;
        Integer page = 0;
        Integer pageSize = 10;
        List<String> statuses = List.of("ASSORTMENT");

        Inventory inventory = createInventory(storeId, "602152", "iPhone 14", true, 3);

        var mockInventoryList = List.of(inventory);

        var mockItemResponse = new ItemInventoryResponse();
        mockItemResponse.setInventoryList(mockInventoryList);
        mockItemResponse.setPageNumber(Long.valueOf(page));
        mockItemResponse.setPageSize(Long.valueOf(pageSize));
        mockItemResponse.setTotalNumberOfItems(1L);
        mockItemResponse.setTotalNumberOfPages(1L);
        mockItemResponse.setLastPage(true);

        when(itemApi.itemAssortmentDetails(page, pageSize, itemGroupId, storeId, searchInput, sortBy, sortDirection.name(), statuses))
            .thenReturn(mockItemResponse);

        MinimumStockLevel stockLevel = new MinimumStockLevel()
            .itemNumber("602152")
            .minimum(5)
            .storeId(storeId);

        when(stockServiceFacade.getMinimumStockLevels(List.of(storeId), List.of("602152")))
            .thenReturn(List.of(stockLevel));

        ItemEnRoute mockItemEnRoute = mock(ItemEnRoute.class);
        when(mockItemEnRoute.getItemNumber()).thenReturn("602152");
        when(mockItemEnRoute.getQuantity()).thenReturn(2);
        when(mockItemEnRoute.getStoreId()).thenReturn(storeId);

        when(storeOrderItemShipmentRepository.findAllItemsEnRoute(List.of(storeId), List.of("602152")))
            .thenReturn(List.of(mockItemEnRoute));

        when(storeOrderService.getActiveOrderItems(storeId, "602152"))
            .thenReturn(List.of(Map.of("quantity", 3)));

        BasketOverviewItem item = BasketOverviewItem.builder()
            .itemNumber("602152")
            .quantity(ItemQuantity.builder()
                .manual(1)
                .automatic(0)
                .headQuarter(0)
                .build())
            .createdBy("someone@yousee.dk")
            .updatedBy("someoneelse@yousee.dk")
            .description("Sample item")
            .ean("1234567890123")
            .manualReplenishmentAllowed(true)
            .build();

        BasketOverview basket = BasketOverview.builder()
            .storeId(storeId)
            .items(List.of(item))
            .build();

        when(basketService.getBasketOverview(storeId)).thenReturn(basket);

        ResponseEntity<OrderViewResponse> response = controller.orderCardsView(
            storeId, itemGroupId, searchInput, sortBy, sortDirection, page, pageSize, statuses);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        OrderViewResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(Result.SUCCESS, body.getResult());
        assertEquals(1, body.getOrderCard().size());

        OrderCard card = body.getOrderCard().get(0);
        assertEquals("602152", card.getItemNumber());
        assertEquals("iPhone 14", card.getDescription());
        assertEquals(5, card.getMinimumStockLevel());
        assertEquals(2, card.getEnRoute());
        assertEquals(3, card.getOrdered());

        assertNotNull(card.getBasketQuantity());
        assertEquals(1, card.getBasketQuantity().getManual());
        assertEquals(0, card.getBasketQuantity().getAutomatic());
        assertEquals(0, card.getBasketQuantity().getHeadQuarter());
        assertEquals(1, card.getBasketQuantity().getTotal());

        assertTrue(card.getManualReplenishmentAllowed());
        assertEquals(3, card.getInStock());
    }

    @Test
    void testGetStockQuantityDetailsForEndOfSales() throws Exception {
        int storeId = 7959;
        String itemGroupId = "RA09";
        String searchInput = "603546";
        String sortBy = "description";
        Sort.Direction sortDirection = Sort.Direction.ASC;
        Integer page = 0;
        Integer pageSize = 10;
        List<String> statuses = List.of("END_OF_SALES");

        Inventory inventory = createInventory(storeId, "603546", "Samsung Galaxy S22", false, 5);

        var mockInventoryList = List.of(inventory);

        var mockItemResponse = new ItemInventoryResponse();
        mockItemResponse.setInventoryList(mockInventoryList);
        mockItemResponse.setPageNumber(Long.valueOf(page));
        mockItemResponse.setPageSize(Long.valueOf(pageSize));
        mockItemResponse.setTotalNumberOfItems(1L);
        mockItemResponse.setTotalNumberOfPages(1L);
        mockItemResponse.setLastPage(true);

        when(itemApi.itemAssortmentDetails(page, pageSize, itemGroupId, storeId, searchInput, sortBy, sortDirection.name(), statuses))
            .thenReturn(mockItemResponse);

        MinimumStockLevel stockLevel = new MinimumStockLevel()
            .itemNumber("603546")
            .minimum(2)
            .storeId(storeId);

        when(stockServiceFacade.getMinimumStockLevels(List.of(storeId), List.of("603546")))
            .thenReturn(List.of(stockLevel));

        ItemEnRoute mockItemEnRoute = mock(ItemEnRoute.class);
        when(mockItemEnRoute.getItemNumber()).thenReturn("603546");
        when(mockItemEnRoute.getQuantity()).thenReturn(1);
        when(mockItemEnRoute.getStoreId()).thenReturn(storeId);

        when(storeOrderItemShipmentRepository.findAllItemsEnRoute(List.of(storeId), List.of("603546")))
            .thenReturn(List.of(mockItemEnRoute));

        when(storeOrderService.getActiveOrderItems(storeId, "603546"))
            .thenReturn(List.of(Map.of("quantity", 4)));

        BasketOverviewItem item = BasketOverviewItem.builder()
            .itemNumber("603546")
            .quantity(ItemQuantity.builder()
                .manual(0)
                .automatic(1)
                .headQuarter(0)
                .build())
            .createdBy("someone@yousee.dk")
            .updatedBy("someoneelse@yousee.dk")
            .description("Samsung Galaxy S22")
            .ean("9876543210987")
            .manualReplenishmentAllowed(false)
            .build();

        BasketOverview basket = BasketOverview.builder()
            .storeId(storeId)
            .items(List.of(item))
            .build();

        when(basketService.getBasketOverview(storeId)).thenReturn(basket);

        ResponseEntity<OrderViewResponse> response = controller.orderCardsView(
            storeId, itemGroupId, searchInput, sortBy, sortDirection, page, pageSize, statuses);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        OrderViewResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(Result.SUCCESS, body.getResult());
        assertEquals(1, body.getOrderCard().size());

        OrderCard card = body.getOrderCard().get(0);
        assertEquals("603546", card.getItemNumber());
        assertEquals("Samsung Galaxy S22", card.getDescription());
        assertEquals(2, card.getMinimumStockLevel());
        assertEquals(1, card.getEnRoute());
        assertEquals(4, card.getOrdered());

        assertNotNull(card.getBasketQuantity());
        assertEquals(0, card.getBasketQuantity().getManual());
        assertEquals(1, card.getBasketQuantity().getAutomatic());
        assertEquals(0, card.getBasketQuantity().getHeadQuarter());
        assertEquals(1, card.getBasketQuantity().getTotal());

        assertFalse(card.getManualReplenishmentAllowed());
        assertEquals(5, card.getInStock());
    }
}
