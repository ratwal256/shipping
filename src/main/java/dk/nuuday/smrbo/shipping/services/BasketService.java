package dk.nuuday.smrbo.shipping.services;

import dk.nuuday.smrbo.model.iris.ChargeAccount;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.model.iris.CustomerDetails;
import dk.nuuday.smrbo.model.iris.DeliveryDetails;
import dk.nuuday.smrbo.model.iris.OrderLine;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.shipping.entities.Basket;
import dk.nuuday.smrbo.shipping.entities.BasketItem;
import dk.nuuday.smrbo.shipping.entities.StoreOrder;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItem;
import dk.nuuday.smrbo.shipping.mappers.BasketMapper;
import dk.nuuday.smrbo.shipping.model.basket.BasketItemType;
import dk.nuuday.smrbo.shipping.model.basket.BasketOverview;
import dk.nuuday.smrbo.shipping.model.basket.BasketOverviewItem;
import dk.nuuday.smrbo.shipping.model.basket.BasketStatus;
import dk.nuuday.smrbo.shipping.model.basket.BulkUpdateBasket;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import dk.nuuday.smrbo.shipping.repositories.BasketItemRepository;
import dk.nuuday.smrbo.shipping.repositories.BasketRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderRepository;
import dk.nuuday.smrbo.shipping.services.facade.IrisServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StoreServiceFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class BasketService {
    public static final int DAILY_AUTOMATIC_ORDER_TIME = 21;
    private final BasketRepository basketRepository;
    private final BasketItemRepository basketItemRepository;
    private final IrisServiceFacade irisServiceFacade;
    private final StockServiceFacade stockServiceFacade;
    private final StoreServiceFacade storeServiceFacade;
    private final StoreOrderRepository storeOrderRepository;
    private final StoreOrderItemRepository storeOrderItemRepository;
    private final BasketMapper basketMapper;

    @Transactional
    public BasketOverview getBasketOverview(final Integer storeId) throws InputErrorException {
        return getBasketOverview(getCurrentBasket(storeId));
    }

    public Basket getCurrentBasket(final Integer storeId) throws InputErrorException {

        final var store = storeServiceFacade.getStore(storeId);
        if (store.isEmpty()) {
            throw new InputErrorException("storeId " + storeId + " does not exist");
        }

        final var basket = basketRepository.findFirstByStoreIdAndStatus(storeId, BasketStatus.OPEN);

        return basket.orElseGet(() -> basketRepository.save(Basket.builder()
            .status(BasketStatus.OPEN)
            .storeId(storeId)
            .orderTime(getNextOrderTime(LocalDateTime.now()))
            .build()));
    }

    public BasketOverview bulkAddAutomaticReplenishment(@NotNull Integer storeId, @NotNull BulkUpdateBasket request) throws InputErrorException {
        log.info("Requested to bulk add automatic replenishment for store {}, items {}", storeId, request.getItems());
        final var basket = getCurrentBasket(storeId);

        for (String itemNumber : request.getItems().keySet()) {
            Integer quantity = request.getItems().get(itemNumber);

            final var basketItem = basket.getItems().stream()
                .filter(item ->
                    itemNumber.equals(item.getItemNumber()) &&
                    item.getType().equals(BasketItemType.AUTOMATIC_ORDER))
                .findFirst();

            if (basketItem.isPresent()) {
                final var existingQuantity = basketItem.get().getQuantity();
                final int newQuantity = quantity + existingQuantity;
                log.info("Adjusting quantity for itemNumber {} from {} to {}", itemNumber, existingQuantity, newQuantity);
                basketItem.get().setQuantity(newQuantity);
                basketItemRepository.save(basketItem.get());
            } else {
                log.info("Adding itemNumber {} with quantity {} to basket", itemNumber, quantity);
                final var newItem = BasketItem.builder()
                    .itemNumber(itemNumber)
                    .quantity(quantity)
                    .basket(basket)
                    .type(BasketItemType.AUTOMATIC_ORDER)
                    .build();
                basketItemRepository.saveAndFlush(newItem);
                basket.getItems().add(newItem);
            }
        }
        return getBasketOverview(basket);
    }

    public BasketOverview changeQuantity(@NotNull final Integer storeId,
                                         @NotNull final String itemNumber,
                                         @NotNull final Integer quantity,
                                         @NotNull final BasketItemType type) throws InputErrorException {

        final var basket = getCurrentBasket(storeId);

        log.info("Requested to update quantity to {} for itemNumber {} on existing basket in store {}, type: {}", quantity, itemNumber, basket.getId(), type);

        final var irisItem = stockServiceFacade.getItemDetailsByItemNumber(itemNumber);
        if (irisItem.isEmpty()) {
            throw new InputErrorException("itemNumber: " + itemNumber + " is unknown in IRIS");
        }

        final var basketItem = basket.getItems().stream()
            .filter(item ->
                itemNumber.equals(item.getItemNumber()) &&
                item.getType().equals(type))
            .findFirst();

        if (basketItem.isPresent()) {
            if (quantity > 0) {
                basketItem.get().setQuantity(quantity);
                basketItemRepository.save(basketItem.get());
            } else {
                basket.getItems().remove(basketItem.get());
                basketRepository.save(basket);
                basketItemRepository.delete(basketItem.get());
            }
        } else {
            final var newItem = BasketItem.builder()
                .itemNumber(itemNumber)
                .quantity(quantity)
                .basket(basket)
                .type(type)
                .build();
            basketItemRepository.saveAndFlush(newItem);

            basket.getItems().add(newItem);
        }

        return getBasketOverview(basket);
    }

    private BasketOverview getBasketOverview(final Basket basket) {
        var basketOverview = basketMapper.toBasketOverview(basket);

        final Map<String, BasketOverviewItem> items = new TreeMap<>();

        for (final BasketItem item : basket.getItems()) {

            if (!items.containsKey(item.getItemNumber())) {
                var basketOverviewItem = BasketOverviewItem.builder()
                    .itemNumber(item.getItemNumber())
                    .build();

                final var irisInformation = stockServiceFacade.getItemDetailsByItemNumber(item.getItemNumber());
                irisInformation.ifPresent(irisStock -> {
                    basketOverviewItem.setDescription(irisStock.getDescription());
                    basketOverviewItem.setEan(irisStock.getEan());
                    basketOverviewItem.setManualReplenishmentAllowed(irisStock.isManualReplenishmentAllowed());
                });

                items.put(item.getItemNumber(), basketOverviewItem);
            }

            var overviewItem = items.get(item.getItemNumber());

            if (item.getType().equals(BasketItemType.AUTOMATIC_ORDER)) {
                overviewItem.getQuantity().setAutomatic(item.getQuantity());
            } else if (item.getType().equals(BasketItemType.DISTRIBUTION_ORDER)) {
                overviewItem.getQuantity().setHeadQuarter(item.getQuantity());
            } else {
                overviewItem.getQuantity().setManual(item.getQuantity());
                overviewItem.setCreatedBy(item.getCreatedBy());
                overviewItem.setUpdatedBy(item.getUpdatedBy());
            }
        }

        basketOverview.setItems(items.values().stream().toList());

        return basketOverview;
    }

    public void convertBasketsToOrders(final Boolean force) {
        var baskets = basketRepository.findAllByStatus(BasketStatus.OPEN);

        for (var basket : baskets) {
            if (basket.getOrderTime().isBefore(LocalDateTime.now()) || (force != null && force)) {

                if (basket.getItems().isEmpty()) {
                    log.info("Basket {} for store {} was empty, deleting", basket.getId(), basket.getStoreId());
                    basketRepository.delete(basket);
                } else {

                    log.info("Create order for basket {} for store id {}", basket.getId(), basket.getStoreId());

                    final var store = storeServiceFacade.getStore(basket.getStoreId()).orElse(null);
                    if (store == null || store.getIrisLocationId() == null || store.getIrisLocationId() == 0) {
                        log.error("The store {} does not exist or has no IRIS location, remove basket", basket.getStoreId());
                        basketItemRepository.deleteAll(basket.getItems());
                        basketRepository.delete(basket);
                        continue;
                    }

                    final var deliveryDetails = new DeliveryDetails()
                        .courier(DeliveryDetails.CourierEnum.POSTNORD)
                        .locationNumber(store.getIrisLocationId())
                        .partialDeliveryAllowed(true)
                        .deliveryMethod(DeliveryDetails.DeliveryMethodEnum.BUSINESS_PARCEL);

                    var chargeAccount = new ChargeAccount()
                        .activity(921000)
                        .financialCode(store.getAoId())
                        .geographicalCode("000000")
                        .productService("000000")
                        .projectNumber("00000")
                        .typeOfWork(0);

                    final var basketOverview = getBasketOverview(basket);

                    List<OrderLine> orderLines = new ArrayList<>();

                    List<StoreOrderItem> orderItems = new ArrayList<>();

                    for (BasketOverviewItem item : basketOverview.getItems()) {
                        if (item.getQuantity().getTotal() > 0) {
                            final var reference = UUID.randomUUID().toString();

                            final var quantity = item.getQuantity();
                            orderItems.add(StoreOrderItem.builder()
                                .reference(reference)
                                .status(ShipmentItemStatus.CREATED)
                                .itemNumber(item.getItemNumber())
                                .quantity(quantity.getTotal())
                                .manualQuantity(quantity.getManual())
                                .automaticQuantity(quantity.getAutomatic())
                                .headquarterQuantity(quantity.getHeadQuarter())
                                .quantityShipped(0)
                                .description(item.getDescription())
                                .createdBy(item.getCreatedBy())
                                .build());

                            orderLines.add(new OrderLine()
                                .deliveryDate(LocalDate.now())
                                .reference(reference)
                                .itemNumber(item.getItemNumber())
                                .quantity(quantity.getTotal())
                                .chargeAccount(chargeAccount)
                            );
                        }
                    }

                    if (orderItems.isEmpty()) {
                        log.info("Basket {} for store {} resulting in 0 order lines, deleting", basket.getId(), basket.getStoreId());
                        basketItemRepository.deleteAll(basket.getItems());
                        basketRepository.delete(basket);
                        continue;
                    }

                    final var customerDetails = new CustomerDetails()
                        .email(store.getEmail())
                        .mobileNumber(store.getPhone().replace(" ", ""));

                    final var orderReference = UUID.randomUUID().toString();

                    final var createOrderRequest = new CreateOrderRequest()
                        .orderType(CreateOrderRequest.OrderTypeEnum.STORE_ORDER)
                        .reference(orderReference)
                        .deliveryDetails(deliveryDetails)
                        .customerDetails(customerDetails)
                        .orderLines(orderLines)
                        .serviceNumber(store.getIrisServiceId());

                    var result = irisServiceFacade.createOrder(createOrderRequest);
                    log.info("Result of create order: {}", result);

                    var order = StoreOrder.builder()
                        .storeId(store.getAoId())
                        .reference(orderReference)
                        .build();

                    storeOrderRepository.save(order);
                    for (var item : orderItems) {
                        item.setStoreOrder(order);
                        storeOrderItemRepository.save(item);
                    }

                    basket.setStatus(BasketStatus.CLOSED);
                    basket.setStoreOrder(order);
                    basketRepository.save(basket);
                }
            }
        }
    }

    @NotNull
    public static LocalDateTime getNextOrderTime(final LocalDateTime now) {
        var validOrderDays = List.of(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY);

        var orderDate = now;

        while (!validOrderDays.contains(orderDate.getDayOfWeek())) {
            orderDate = orderDate.plusDays(1);
        }

        if (orderDate.getHour() >= DAILY_AUTOMATIC_ORDER_TIME) {
            orderDate = orderDate.plusDays(1);
        }

        return orderDate.toLocalDate().atTime(DAILY_AUTOMATIC_ORDER_TIME, 0);
    }

}
