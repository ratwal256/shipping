package dk.nuuday.smrbo.shipping.services;

import dk.nuuday.smrbo.model.stock.ReturnItemsRequest;
import dk.nuuday.smrbo.model.stock.StockItemEvent;
import dk.nuuday.smrbo.model.stock.StoreItem;
import dk.nuuday.smrbo.model.stock.UnitDetails;
import dk.nuuday.smrbo.model.stock.UnitDetailsResponse;
import dk.nuuday.smrbo.shipping.model.shipment.store.ItemPendingShipment;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ItemsPendingShipmentService {
    private final StockServiceFacade stockServiceFacade;

    public List<ItemPendingShipment> getItemsPendingShipment(final Integer storeId, final String itemGroup, final Integer page, final Integer pageSize) {

        var returnItems = new ArrayList<ItemPendingShipment>();
        var itemsInLocalStock = stockServiceFacade.getItemsInLocalStock(storeId, UnitDetails.StatusTypeEnum.PENDING_SHIPMENT, itemGroup, page, pageSize);

        for (var inventory : itemsInLocalStock.getInventoryList()) {

            // Sometimes we also get items with other status codes so do extra filter fow now
            var itemsList = inventory.getStoreItems().get(storeId + "").get(StoreItem.StatusEnum.PENDING_SHIPMENT.name()).stream()
                .filter(item -> item.getStatus() == StoreItem.StatusEnum.PENDING_SHIPMENT).toList();

            var itemDetails = inventory.getItemDetails();

            for (var item : itemsList) {

                var returnItem = ItemPendingShipment.builder()
                    .itemNumber(item.getItemNumber())
                    .ean(itemDetails.getEan())
                    .description(itemDetails.getDescription())
                    .imageUrl(itemDetails.getImageUrl())
                    .stockItemId(item.getStockItemId())
                    .build();

                if (!item.getItems().isEmpty()) {
                    log.info("Getting item details for item: {}", item.getItems().get(0));
                    var unitDetails = stockServiceFacade.getItemDetailsUnit(item.getItems().get(0));
                    setReasonAndComment(unitDetails, returnItem);
                    returnItem.setSerialDetails(item.getItems().get(0));
                } else {
                    log.info("Getting item details for stock item id: {}", item.getStockItemId());
                    var unitDetails = stockServiceFacade.getItemDetailsUnit(item.getStockItemId());
                    setReasonAndComment(unitDetails, returnItem);
                }

                returnItems.add(returnItem);
            }
        }

        return returnItems;
    }

    private void setReasonAndComment(final UnitDetailsResponse unitDetails, final ItemPendingShipment returnItem) {
        final var stockItemEvents = unitDetails.getUnitDetails().getStockItemEvents();

        final var visitationEvent = stockItemEvents.stream()
            .filter(stockItemEvent -> stockItemEvent.getEvent() == StockItemEvent.EventEnum.ITEM_MOVED_TO_VISITATION)
            .findFirst();

        if (visitationEvent.isPresent()) {
            if (visitationEvent.get().getKey() == StockItemEvent.KeyEnum.REASON) {
                returnItem.setReturnReason(ReturnItemsRequest.ReturnReasonEnum.fromValue(visitationEvent.get().getValue()));
            } else {
                returnItem.setReturnComment(visitationEvent.get().getValue());
            }
        } else {
            var lastEvent = stockItemEvents.get(0);
            returnItem.setReturnComment(lastEvent.getValue());
        }
    }
}
