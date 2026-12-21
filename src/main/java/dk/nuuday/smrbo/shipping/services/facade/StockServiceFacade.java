package dk.nuuday.smrbo.shipping.services.facade;

import dk.nuuday.smrbo.model.stock.AddItemRequest;
import dk.nuuday.smrbo.model.stock.AddItemResponse;
import dk.nuuday.smrbo.model.stock.AddNonSerialItemRequest;
import dk.nuuday.smrbo.model.stock.ItemDetails;
import dk.nuuday.smrbo.model.stock.ItemDetailsResponse;
import dk.nuuday.smrbo.model.stock.ItemInventoryResponse;
import dk.nuuday.smrbo.model.stock.MinimumStockLevel;
import dk.nuuday.smrbo.model.stock.MinimumStockLevelsResponse;
import dk.nuuday.smrbo.model.stock.ReservationStatus;
import dk.nuuday.smrbo.model.stock.ScanItemResponse;
import dk.nuuday.smrbo.model.stock.SerialDetail;
import dk.nuuday.smrbo.model.stock.StoreItem;
import dk.nuuday.smrbo.model.stock.StoreItemsStatusResponse;
import dk.nuuday.smrbo.model.stock.UnitDetails;
import dk.nuuday.smrbo.model.stock.UnitDetailsResponse;
import dk.nuuday.smrbo.model.stock.UpdateItemResponse;
import dk.nuuday.smrbo.model.stock.UpdateSerialItemRequest;
import dk.nuuday.smrbo.model.stock.UpdateStatusNonSerialItemRequest;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.stock.AutomaticReplenishmentApi;
import dk.nuuday.smrbo.stock.ItemApi;
import dk.nuuday.smrbo.stock.StockApi;
import dk.nuuday.smrbo.stock.StockManagementApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class StockServiceFacade {
    private final StockApi stockApi;
    private final StockManagementApi stockManagementApi;
    private final ItemApi itemApi;
    private final AutomaticReplenishmentApi automaticReplenishmentApi;

    public ScanItemResponse scanItem(final String identifier) {
        log.info("Scanning item with identifier {}", identifier);
        return itemApi.scanItem(identifier, null);
    }

    public Optional<ReservationStatus> getReservationStatus(final String rootReference) {
        try {
            final var reservationStatus = stockApi.getReservationStatus(rootReference);
            return Optional.of(reservationStatus.getReservationStatus());
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.BAD_REQUEST) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    @Cacheable(cacheNames = "item_metadata", key = "'ean-' + #ean")
    public Optional<ItemDetails> getItemDetailsByEan(final String ean) {
        try {
            ItemDetailsResponse itemDetailsByEan = itemApi.getItemDetailsByEan(ean, null);
            if (itemDetailsByEan.getResult() == ItemDetailsResponse.ResultEnum.SUCCESS) {
                return Optional.of(itemDetailsByEan.getItemDetails());
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.BAD_REQUEST) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    @Cacheable(cacheNames = "item_metadata", key = "'itemnumber-' + #itemNumber")
    public Optional<ItemDetails> getItemDetailsByItemNumber(final String itemNumber) {
        try {
            ItemDetailsResponse itemDetailsByEan = itemApi.getItemDetails(itemNumber, null);
            if (itemDetailsByEan.getResult() == ItemDetailsResponse.ResultEnum.SUCCESS) {
                return Optional.of(itemDetailsByEan.getItemDetails());
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.BAD_REQUEST) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    @Cacheable(cacheNames = "item_serial_type", key = "'itemnumber-' + #itemNumber")
    public ItemDetails.ItemSerialTypeEnum getItemSerialType(final String itemNumber) {
        try {
            final var itemDetails = itemApi.getItemDetails(itemNumber, null);
            if (itemDetails.getResult() == ItemDetailsResponse.ResultEnum.SUCCESS) {
                return itemDetails.getItemDetails().getItemSerialType();
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.BAD_REQUEST) {
                return ItemDetails.ItemSerialTypeEnum.NONE;
            }
        }
        return ItemDetails.ItemSerialTypeEnum.NONE;
    }

    public StoreItemsStatusResponse getItemCountGroupedByStatus(final String itemNumber, final Integer storeId) {
        return itemApi.getItemCountGroupedByStatus(itemNumber, storeId);
    }

    public AddItemResponse addItemToStock(final AddItemRequest addItemRequest) {
        return stockManagementApi.addToStock(addItemRequest);
    }

    public AddItemResponse addNonSerializedItemToStock(final AddNonSerialItemRequest addItemRequest) {
        return stockManagementApi.addToStockNonSerial(addItemRequest);
    }

    public ItemInventoryResponse getItemsInLocalStock(final Integer storeId, UnitDetails.StatusTypeEnum status, final String itemGroupId, final Integer page, final Integer pageSize) {
        return itemApi.itemsInLocalStock(page, pageSize, itemGroupId, storeId, null, null, status.toString(), "itemNumber", "ASC");
    }

    public UnitDetailsResponse getItemDetailsUnit(final SerialDetail serialDetail) {
        return itemApi.itemDetailsUnit(serialDetail.getType().toString(), serialDetail.getValue());
    }

    public UnitDetailsResponse getItemDetailsUnit(final Long stockItemId) {
        return itemApi.getUnitDetailsFromStockItemId(stockItemId);
    }

    public UpdateItemResponse updateNonSerialStatus(final UpdateStatusNonSerialItemRequest request) {
        return stockManagementApi.updateNonSerialStatus(request);
    }

    public UpdateItemResponse updateSerialStatus(final UpdateSerialItemRequest request) {
        return stockManagementApi.updateSerialStatus(request);
    }

    public List<StoreItem> getLocalStoreItems(final String itemNumber, final UnitDetails.StatusTypeEnum status) {
        return getLocalStoreItems(itemNumber, null, status);
    }

    public List<StoreItem> getLocalStoreItems(final String itemNumber, final Integer storeId, final UnitDetails.StatusTypeEnum status) {
        final var items = itemApi.getLocalStoreItems(itemNumber, storeId);
        if (items.getStoreItems().containsKey(status.toString())) {
            return items.getStoreItems().get(status.toString());
        }
        return Collections.emptyList();
    }

    public List<MinimumStockLevel> getMinimumStockLevels(final List<Integer> storeIds, final List<String> itemNumbers) {
        if (storeIds.isEmpty() || itemNumbers.isEmpty()) {
            return Collections.emptyList();
        }

        final var response = automaticReplenishmentApi.getMinimumStockLevels(storeIds, itemNumbers);
        if (response.getResult() == MinimumStockLevelsResponse.ResultEnum.SUCCESS && response.getMinimumStockLevels() != null) {
            return response.getMinimumStockLevels();
        }
        return Collections.emptyList();
    }

    public void cancelReservation(final String reference) throws InputErrorException {
        log.info(">>> cancelReservation reference: {}", reference);

        try {
            stockApi.cancelReservation(null, reference);

            log.info("<<< cancelReservation succeeded for reference {}", reference);

        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new InputErrorException("Invalid reservation reference " + reference);
            }
            log.error("Unexpected HTTP error while cancelling reservation with reference {}", reference, e);
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error while cancelling reservation with reference {}", reference, e);
            throw new RuntimeException("Failed to cancel reservation for reference " + reference, e);
        }
    }



}
