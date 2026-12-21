package dk.nuuday.smrbo.shipping.services;

import dk.nuuday.smrbo.model.stock.AddItemRequest;
import dk.nuuday.smrbo.model.stock.AddItemResponse;
import dk.nuuday.smrbo.model.stock.AddNonSerialItemRequest;
import dk.nuuday.smrbo.model.stock.Item;
import dk.nuuday.smrbo.model.stock.ItemDetails;
import dk.nuuday.smrbo.model.stock.ScanItemResponse;
import dk.nuuday.smrbo.model.stock.SerialDetail;
import dk.nuuday.smrbo.model.stock.UpdateItemResponse;
import dk.nuuday.smrbo.model.stock.UpdateStatusNonSerialItemRequest;
import dk.nuuday.smrbo.platform.rest.security.AuthenticationService;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.entities.Shipment;
import dk.nuuday.smrbo.shipping.entities.StoreOrderItemShipment;
import dk.nuuday.smrbo.shipping.entities.StoreTransferItem;
import dk.nuuday.smrbo.shipping.entities.UnexpectedShipmentItem;
import dk.nuuday.smrbo.shipping.model.ShipmentType;
import dk.nuuday.smrbo.shipping.model.receiving.Action;
import dk.nuuday.smrbo.shipping.model.receiving.Destination;
import dk.nuuday.smrbo.shipping.model.receiving.ScannedItemResponse;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetailsType;
import dk.nuuday.smrbo.shipping.model.shipment.store.ScannedItem;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipment;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentItem;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentsResponse;
import dk.nuuday.smrbo.shipping.repositories.ShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreOrderItemShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreTransferItemRepository;
import dk.nuuday.smrbo.shipping.repositories.UnexpectedShipmentItemRepository;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StoreServiceFacade;
import dk.nuuday.smrbo.shipping.utils.SerialDetailUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreShipmentService {
    private static final String WAREHOUSE_NAME = "Logistik Center";
    private static final String IDENTIFIER_PREFIX = "Identifier ";
    private static final String FAILED_TO_ADD_ITEM_TO_STOCK = "Failed to add item to stock: ";

    private final StoreOrderItemShipmentRepository storeOrderItemShipmentRepository;
    private final UnexpectedShipmentItemRepository unexpectedShipmentItemRepository;
    private final StockServiceFacade stockServiceFacade;
    private final ShipmentRepository shipmentRepository;
    private final StoreServiceFacade storeServiceFacade;
    private final AuthenticationService authenticationService;
    private final StoreTransferItemRepository storeTransferItemRepository;

    @Transactional
    public ScannedItemResponse addUnexpectedItem(final String trackingNumber, final String ean, final String serialno) throws InputErrorException {
        var storeShipment = getStoreShipment(trackingNumber);

        var scannedItemResult = stockServiceFacade.scanItem(ean);
        var scannedItemNumber = scannedItemResult.getItemDetails() != null ? scannedItemResult.getItemDetails().getItemNumber() : "";
        var detailType = scannedItemResult.getItemDetails() != null ? scannedItemResult.getItemDetails().getItemSerialType() : ItemDetails.ItemSerialTypeEnum.NONE;

        var expectedItem = storeShipment.getItems()
            .stream()
            .filter(
                shipmentItem -> shipmentItem.getItemNumber().equals(scannedItemNumber) &&
                    shipmentItem.getExpectedQuantity() > 0 &&
                    (serialno == null || detailType == ItemDetails.ItemSerialTypeEnum.NONE || shipmentItem.getExpectedSerialDetails().stream().anyMatch(serialDetails -> serialno.equals(serialDetails.getValue())))
            ).findFirst();

        if (expectedItem.isPresent()) {
            throw new InputErrorException("Item with EAN number " + ean + " was expected in shipment");
        }

        var irisItemByEan = stockServiceFacade.getItemDetailsByEan(ean);
        if (irisItemByEan.isEmpty()) {
            throw new InputErrorException("EAN number " + ean + " is not known by IRIS");
        }

        var scannedItem = getScannedItem(irisItemByEan.get());

        if (scannedItem.getSerialDetailsType() == SerialDetailsType.NONE && StringUtils.isNotEmpty(serialno)) {
            throw new InputErrorException("EAN number " + ean + " does not requires serialno to be specified");
        }

        if (scannedItem.getSerialDetailsType() != SerialDetailsType.NONE && StringUtils.isEmpty(serialno)) {
            throw new InputErrorException("EAN number " + ean + " requires serialno to be specified");
        }


        if (scannedItem.getSerialDetailsType() != SerialDetailsType.NONE && scannedItem.getSerialDetailsType() == SerialDetailsType.IMEI && StringUtils.isEmpty(serialno)) {
            throw new InputErrorException("IMEI number is EMPTY");
        }

          if(scannedItem.getSerialDetailsType()==SerialDetailsType.IMEI){
              if(!SerialDetailUtils.isValidImei(serialno)){
                  throw new InputErrorException("IMEI number" + serialno + " is not valid");
              }
          }

        if (StringUtils.isNotEmpty(serialno) && storeShipment.getItems().stream()
            .anyMatch(shipmentItem -> ean.equals(shipmentItem.getEan()) &&
                shipmentItem.getReceivedSerialDetails().stream().anyMatch(serial -> serialno.equals(serial.getValue())))) {

            throw new InputErrorException("Serial number " + serialno + " has already been scanned");
        }

        final var shipment = shipmentRepository.findShipmentByTrackingNumber(trackingNumber);
        var unexpectedShipmentItem = unexpectedShipmentItemRepository.findByShipmentAndItemNumber(shipment, scannedItem.getItemNumber());
        if (unexpectedShipmentItem == null) {
            unexpectedShipmentItem = UnexpectedShipmentItem.builder()
                .itemNumber(scannedItem.getItemNumber())
                .shipment(shipment)
                .build();

            shipment.getUnexpectedShipmentItems().add(unexpectedShipmentItem);
        }

        unexpectedShipmentItem.setReceivedQuantity(nullSafeIncrement(unexpectedShipmentItem.getReceivedQuantity()));
        if (StringUtils.isNotEmpty(serialno)) {
            if (unexpectedShipmentItem.getReceivedSerialNumbers() == null) {
                unexpectedShipmentItem.setReceivedSerialNumbers(List.of(serialno));
            } else {
                var newReceivedList = new ArrayList<>(unexpectedShipmentItem.getReceivedSerialNumbers());
                newReceivedList.add(serialno);
                unexpectedShipmentItem.setReceivedSerialNumbers(newReceivedList);
            }

            var serialType = getSerialDetails(serialno, scannedItem.getItemNumber());
            scannedItem.setSerialDetails(List.of(
                new SerialDetail()
                    .value(serialno)
                    .type(SerialDetail.TypeEnum.fromValue(serialType.getType().name()))));
        }

        unexpectedShipmentItemRepository.saveAndFlush(unexpectedShipmentItem);

        addItemToStock(storeShipment, scannedItem, getDestination(scannedItem.getSerialDetailsType(), scannedItem.getDescription()));

        return ScannedItemResponse.builder()
            .action(Action.UNEXPECTED_ITEM)
            .message("Unexpected item with EAN number " + ean + " added")
            .result(Result.SUCCESS)
            .sendTo(Destination.UNEXPECTED)
            .item(scannedItem)
            .shipment(getStoreShipment(trackingNumber))
            .build();
    }

    @Transactional
    public ScannedItemResponse confirmQuantity(final String trackingNumber, final String ean, final Integer confirmedQuantity) throws InputErrorException {
        var storeShipment = getStoreShipment(trackingNumber);

        var itemOptional = storeShipment.getItems().stream()
            .filter(shipmentItem -> ean.equals(shipmentItem.getEan())).findFirst();

        if (itemOptional.isEmpty()) {
            throw new InputErrorException("Found no item with EAN " + ean + " in shipment with trackingNumber " + trackingNumber);
        }

        var item = itemOptional.get();

        if (confirmedQuantity <= item.getExpectedQuantity()) {
            throw new InputErrorException("Confirmed quantity must be higher than expected quantity " + item.getExpectedQuantity());
        }

        if (confirmedQuantity < item.getReceivedQuantity()) {
            throw new InputErrorException("Confirmed quantity must be higher than currently received quantity " + item.getReceivedQuantity());
        }

        var irisItemByEan = stockServiceFacade.getItemDetailsByEan(ean);
        if (irisItemByEan.isEmpty()) {
            throw new InputErrorException("Could not find IRIS info for EAN " + ean);
        }

        var scannedItem = getScannedItem(irisItemByEan.get());
        scannedItem.setReceivedQuantity(nullSafeIncrement(item.getReceivedQuantity()));
        scannedItem.setExpectedQuantity(item.getExpectedQuantity());

        for (int i = item.getReceivedQuantity(); i <= confirmedQuantity; i++) {
            addItemToStock(storeShipment, scannedItem, getDestination(item.getSerialType(), scannedItem.getDescription()));
        }

        var storeOrderItemShipment = storeOrderItemShipmentRepository.findById(item.getId()).orElse(null);
        if (storeOrderItemShipment != null) {
            log.info("Updating received quantity to {} for storeOrderItemShipment {}", confirmedQuantity, storeOrderItemShipment.getId());
            storeOrderItemShipment.setReceivedQuantity(confirmedQuantity);
            storeOrderItemShipmentRepository.save(storeOrderItemShipment);
        }

        return ScannedItemResponse.builder()
            .action(Action.ADD_TO_STOCK)
            .message("Quantity of EAN " + ean + " changed to " + confirmedQuantity)
            .result(Result.SUCCESS)
            .sendTo(Destination.DISPLAY)
            .item(scannedItem)
            .shipment(getStoreShipment(trackingNumber))
            .build();
    }

    public StoreShipment forceCompleteShipment(final String trackingNumber) throws InputErrorException {
        var storeShipment = getStoreShipment(trackingNumber);

        if (storeShipment.getStatus() != StoreShipmentStatus.COMPLETED) {
            final var shipment = shipmentRepository.findShipmentByTrackingNumber(trackingNumber);
            shipment.setStatus(StoreShipmentStatus.COMPLETED);
            shipmentRepository.save(shipment);
            storeShipment.setStatus(shipment.getStatus());
        } else {
            throw new InputErrorException("Shipment was already completed");
        }

        return storeShipment;
    }

    @Transactional
    public ScannedItemResponse scanItem(final String trackingNumber, final String identifier) throws InputErrorException {
        var storeShipment = getStoreShipment(trackingNumber);

        var scannedItem = scanItemWithRetry(identifier);

        var scannedItemNumber = scannedItem.getItemDetails() != null ? scannedItem.getItemDetails().getItemNumber() : "";

        var shipmentItems = storeShipment.getItems()
            .stream()
            .filter(
                shipmentItem -> shipmentItem.getExpectedQuantity() > 0 &&
                    identifier.equals(shipmentItem.getEan()) ||
                    (scannedItem.getItemDetails() != null && scannedItem.getItemDetails().getItemSerialType() == ItemDetails.ItemSerialTypeEnum.NONE &&
                        shipmentItem.getItemNumber().equals(scannedItemNumber)) ||
                    shipmentItem.getExpectedSerialDetails().stream().anyMatch(serialDetails -> identifier.equals(serialDetails.getValue()))
            ).toList();

        if (shipmentItems.isEmpty()) {

            final var storeOrderItemShipment = storeOrderItemShipmentRepository.findStoreOrderItemShipmentBySerialNumbersContaining(identifier);
            final var storeTransferItems = storeTransferItemRepository.findStoreTransferItemBySerialNumber(identifier, storeShipment.getStoreId());
            if (storeOrderItemShipment.isPresent() || !storeTransferItems.isEmpty()) {
                final var itemNumber = storeOrderItemShipment.isPresent() ?
                    storeOrderItemShipment.get().getStoreOrderItem().getItemNumber() :
                    storeTransferItems.get(0).getItemNumber();

                final var irisItem = stockServiceFacade.getItemDetailsByItemNumber(itemNumber);
                if (irisItem.isPresent()) {

                    if (storeShipment.getItems().stream()
                        .anyMatch(shipmentItem -> itemNumber.equals(shipmentItem.getItemNumber()) &&
                            shipmentItem.getReceivedSerialDetails().stream().anyMatch(serial -> identifier.equals(serial.getValue())))) {

                        ScannedItem scanItem = getScannedItem(irisItem.get());
                        return ScannedItemResponse.builder()
                            .action(Action.DUPLICATE_ITEM)
                            .message(IDENTIFIER_PREFIX + identifier + " already registered")
                            .result(Result.INPUT_ERROR)
                            .item(scanItem)
                            .sendTo(getDestination(scanItem.getSerialDetailsType(), irisItem.get().getDescription()))
                            .shipment(storeShipment)
                            .build();

                    }

                    Shipment otherShipment = storeOrderItemShipment.isPresent() && storeOrderItemShipment.get().getShipment() != null
                        ? storeOrderItemShipment.get().getShipment()
                        : (storeTransferItems != null && !storeTransferItems.isEmpty() && storeTransferItems.get(0) != null
                        && storeTransferItems.get(0).getShipment()
                        != null
                        ? storeTransferItems.get(0).getShipment()
                        : null);

                    if (otherShipment != null && otherShipment.getStoreId().equals(storeShipment.getStoreId())) {
                        final var otherTrackingNo = otherShipment.getTrackingNumber();
                        log.info("Item was found with another tracking number {}", otherTrackingNo);
                        final var scannedItemResponse = scanItem(otherTrackingNo, identifier);

                        // Stay in the current shipment
                        scannedItemResponse.setShipment(storeShipment);
                        return scannedItemResponse;
                    } else if (otherShipment == null) {
                        if (storeOrderItemShipment.isPresent() && storeOrderItemShipment.get().getStoreOrderItem().getStoreOrder().getStoreId().equals(storeShipment.getStoreId())) {

                            final ScannedItemResponse scannedItemResponse = new ScannedItemResponse();
                            scannedItemResponse.setShipment(storeShipment);
                            return scannedItemResponse;
                        }


                    } else {
                        log.info("We are scanning package {} to store {}, but item is in {} to store {}",
                            storeShipment.getTrackingNumber(), storeShipment.getStoreId(), otherShipment.getTrackingNumber(), otherShipment.getStoreId());
                    }
                }
            }

            var irisItemByEan = stockServiceFacade.getItemDetailsByEan(identifier);

            if (irisItemByEan.isPresent()) {

                var irisItem = irisItemByEan.get();
                ScannedItem itemScanned = getScannedItem(irisItem);

                if (irisItem.getItemSerialType() != ItemDetails.ItemSerialTypeEnum.NONE) {
                    return buildScanSerialNumberResponse(identifier, storeShipment, itemScanned);
                }

                ScannedItemResponse response = addUnexpectedItem(trackingNumber, irisItem.getEan(), null);
                response.setAction(Action.UNEXPECTED_ITEM);
                response.setMessage(IDENTIFIER_PREFIX + identifier + " not found in shipment");
                response.setResult(Result.INPUT_ERROR);
                response.setSendTo(Destination.UNEXPECTED);
                return response;
            }

            if (SerialDetailUtils.isValidImei(identifier)) {
                return ScannedItemResponse.builder()
                    .action(Action.UNKNOWN_IMEI)
                    .message("IMEI " + identifier + " not found in shipment")
                    .result(Result.INPUT_ERROR)
                    .sendTo(Destination.RETRY)
                    .shipment(storeShipment)
                    .build();
            }

            return ScannedItemResponse.builder()
                .action(Action.UNKNOWN_ITEM)
                .message(IDENTIFIER_PREFIX + identifier + " cannot be matched against shipment or item catalog")
                .result(Result.INPUT_ERROR)
                .sendTo(Destination.RETRY)
                .shipment(storeShipment)
                .build();
        }

        // If we have an item where received is still below expected we choose that,
        // otherwise just the first one.
        var item = shipmentItems.stream()
            .filter(shipmentItem -> shipmentItem.getReceivedQuantity() < shipmentItem.getExpectedQuantity())
            .findFirst().orElse(shipmentItems.get(0));

        // In case a shipment contains multiple items with the same itemNumber but from
        // multiple orders, we need to find the correct counts
        final var receivedQuantity = item.getSerialType() == SerialDetailsType.NONE ?
            shipmentItems.stream().mapToInt(StoreShipmentItem::getReceivedQuantity).sum() :
            item.getReceivedQuantity();

        final var expectedQuantity = item.getSerialType() == SerialDetailsType.NONE ?
            shipmentItems.stream().mapToInt(StoreShipmentItem::getExpectedQuantity).sum() :
            item.getExpectedQuantity();

        var itemScanned = ScannedItem.builder()
            .itemNumber(item.getItemNumber())
            .productType(item.getProductType())
            .ean(item.getEan())
            .manufacturer(item.getManufacturer())
            .description(item.getDescription())
            .receivedQuantity(receivedQuantity)
            .expectedQuantity(expectedQuantity)
            .serialDetailsType(item.getSerialType())
            .build();

        if (!item.getExpectedSerialDetails().isEmpty() && identifier.equals(item.getEan())) {
            return buildScanSerialNumberResponse(identifier, storeShipment, itemScanned);
        }

        if (receivedQuantity >= expectedQuantity && item.getSerialType() == SerialDetailsType.NONE) {
            return ScannedItemResponse.builder()
                .action(Action.ERROR_TOO_MANY_ITEMS)
                .message("Already registered the expected " + expectedQuantity + " items of " + item.getDescription())
                .result(Result.INPUT_ERROR)
                .item(itemScanned)
                .sendTo(Destination.DISPLAY)
                .shipment(storeShipment)
                .build();

        } else if (item.getReceivedSerialDetails().stream().anyMatch(detail -> detail.getValue().equals(identifier))) {

            var details = getSerialDetails(identifier, item.getItemNumber());
            var serialDetails = List.of(new SerialDetail()
                .type(SerialDetail.TypeEnum.fromValue(details.getType().name()))
                .value(details.getValue()));

            itemScanned.setSerialDetails(serialDetails);

            return ScannedItemResponse.builder()
                .action(Action.DUPLICATE_ITEM)
                .message(IDENTIFIER_PREFIX + identifier + " already registered")
                .result(Result.INPUT_ERROR)
                .item(itemScanned)
                .sendTo(getDestination(item.getSerialType(), item.getDescription()))
                .shipment(storeShipment)
                .build();
        }

        item.setReceivedQuantity(nullSafeIncrement(item.getReceivedQuantity()));
        itemScanned.setReceivedQuantity(nullSafeIncrement(receivedQuantity));

        var serialDetails = item.getExpectedSerialDetails().stream().filter(detail -> identifier.equals(detail.getValue())).findFirst();
        serialDetails.ifPresent(details -> itemScanned.getSerialDetails().add(
            new SerialDetail()
                .value(identifier)
                .type(SerialDetail.TypeEnum.fromValue(details.getType().name())))
        );

        Destination sendTo = getDestination(item.getSerialType(), item.getDescription());
        item.setSendTo(sendTo);

        addItemToStock(storeShipment, itemScanned, sendTo);

        if (storeShipment.getType() == ShipmentType.FROM_WAREHOUSE) {
            var storeOrderItemShipment = storeOrderItemShipmentRepository.findById(item.getId()).orElseThrow();
            storeOrderItemShipment.setReceivedQuantity(nullSafeIncrement(storeOrderItemShipment.getReceivedQuantity()));
            if (serialDetails.isPresent()) {
                storeOrderItemShipment.getReceivedSerialNumbers().add(serialDetails.get().getValue());
                var newReceivedList = new ArrayList<>(item.getReceivedSerialDetails());
                newReceivedList.add(serialDetails.get());
                item.setReceivedSerialDetails(newReceivedList);
            }
            storeOrderItemShipmentRepository.save(storeOrderItemShipment);
        } else {
            var storeTransferItem = storeTransferItemRepository.findById(item.getId()).orElseThrow();
            storeTransferItem.setReceivedQuantity(nullSafeIncrement(storeTransferItem.getReceivedQuantity()));
            if (serialDetails.isPresent()) {
                storeTransferItem.getReceivedSerialNumbers().add(serialDetails.get().getValue());
                var newReceivedList = new ArrayList<>(item.getReceivedSerialDetails());
                newReceivedList.add(serialDetails.get());
                item.setReceivedSerialDetails(newReceivedList);
            }
            storeTransferItemRepository.save(storeTransferItem);
        }

        var updatedShipment = updateShipmentStatus(trackingNumber);
        storeShipment.setStatus(updatedShipment.getStatus());
        storeShipment.setHandledBy(authenticationService.getLoggedInUsername());

        var shipment = shipmentRepository.findShipmentByTrackingNumber(trackingNumber);
        shipment.setHandledBy(storeShipment.getHandledBy());
        shipmentRepository.save(shipment);

        return ScannedItemResponse.builder()
            .action(Action.ADD_TO_STOCK)
            .message("Item added to stock")
            .result(Result.SUCCESS)
            .sendTo(sendTo)
            .item(itemScanned)
            .shipment(storeShipment)
            .build();
    }

    private static ScannedItemResponse buildScanSerialNumberResponse(String identifier, StoreShipment storeShipment, ScannedItem itemScanned) {
        return ScannedItemResponse.builder()
            .action(Action.SCAN_SERIAL_NO)
            .message(IDENTIFIER_PREFIX + identifier + " is EAN, but serial no/IMEI is expected for item")
            .result(Result.INPUT_ERROR)
            .item(itemScanned)
            .sendTo(Destination.RETRY)
            .shipment(storeShipment)
            .build();
    }

    private Integer nullSafeIncrement(final Integer currentValue) {
        return (currentValue == null ? 0 : currentValue) + 1;
    }

    private void addItemToStock(final StoreShipment storeShipment, final ScannedItem itemScanned, final Destination sendTo) throws InputErrorException {
        log.info("Adding scanned item {} to stock in store {}", itemScanned, storeShipment.getStoreId());
        try {

            final var event = storeShipment.getType() == ShipmentType.FROM_WAREHOUSE ?
                AddItemRequest.EventEnum.ITEM_RECEIVED_FROM_SUPPLIER :
                AddItemRequest.EventEnum.ITEM_RECEIVED_FROM_STORE;

            if (itemScanned.getSerialDetailsType() != SerialDetailsType.NONE) {
                var addItemRequest = new AddItemRequest()
                    .storeId(storeShipment.getStoreId())
                    .eventKey(AddItemRequest.EventKeyEnum.SHIPMENT_ID)
                    .eventValue(storeShipment.getTrackingNumber())
                    .event(event)
                    .status(sendTo == Destination.DEMO ? AddItemRequest.StatusEnum.DEMO : AddItemRequest.StatusEnum.SELLABLE)
                    .item(new Item().itemNumber(itemScanned.getItemNumber()).serialDetail(itemScanned.getSerialDetails()));

                if (storeShipment.getType() == ShipmentType.FROM_WAREHOUSE) {
                    var requisitionNumber = storeShipment.getItems().stream().filter(storeShipmentItem -> storeShipmentItem.getItemNumber().contains(itemScanned.getItemNumber()))
                        .map(storeShipmentItem -> storeShipmentItem.getIrisOrderId())
                        .findFirst().orElse(0);

                    if(requisitionNumber !=0) {
                        addItemRequest.secondaryKey(AddItemRequest.SecondaryKeyEnum.REQUISITION_NO)
                            .secondaryValue(String.valueOf(requisitionNumber));
                    }
                }

                var stockAddResponse = stockServiceFacade.addItemToStock(addItemRequest);
                if (stockAddResponse.getResult() != AddItemResponse.ResultEnum.SUCCESS) {
                    throw new InputErrorException(FAILED_TO_ADD_ITEM_TO_STOCK + stockAddResponse.getMessage());
                }
            } else {

                if (storeShipment.getType() == ShipmentType.FROM_WAREHOUSE) {

                    var requisitionNumber = storeShipment.getItems().stream().filter(storeShipmentItem -> storeShipmentItem.getItemNumber().contains(itemScanned.getItemNumber()))
                        .map(storeShipmentItem -> storeShipmentItem.getIrisOrderId())
                        .findFirst().orElse(0);

                    var addItemRequest = new AddNonSerialItemRequest()
                        .storeId(storeShipment.getStoreId())
                        .eventKey(AddNonSerialItemRequest.EventKeyEnum.SHIPMENT_ID)
                        .eventValue(storeShipment.getTrackingNumber())
                        .event(AddNonSerialItemRequest.EventEnum.ITEM_RECEIVED_FROM_SUPPLIER)
                        .itemNumber(itemScanned.getItemNumber())
                        .status(sendTo == Destination.DEMO ? AddNonSerialItemRequest.StatusEnum.DEMO : AddNonSerialItemRequest.StatusEnum.SELLABLE)
                        .itemCount(1);

                    if(requisitionNumber !=0) {
                        addItemRequest.secondaryKey(AddNonSerialItemRequest.SecondaryKeyEnum.REQUISITION_NO)
                            .secondaryValue(String.valueOf(requisitionNumber));
                    }

                    var stockAddResponse = stockServiceFacade.addNonSerializedItemToStock(addItemRequest);
                    if (stockAddResponse.getResult() != AddItemResponse.ResultEnum.SUCCESS) {
                        throw new InputErrorException(FAILED_TO_ADD_ITEM_TO_STOCK + stockAddResponse.getMessage());
                    }
                } else {

                    var updateRequest = new UpdateStatusNonSerialItemRequest()
                        .storeId(storeShipment.getSenderStoreId())
                        .toStoreId(storeShipment.getStoreId())
                        .location(UpdateStatusNonSerialItemRequest.LocationEnum.IN_STORE)
                        .toStatus(sendTo == Destination.DEMO ? UpdateStatusNonSerialItemRequest.ToStatusEnum.DEMO : UpdateStatusNonSerialItemRequest.ToStatusEnum.SELLABLE)
                        .fromStatus(UpdateStatusNonSerialItemRequest.FromStatusEnum.SENT_TO_OTHER_STORE)
                        .itemCount(1)
                        .itemNumber(itemScanned.getItemNumber())
                        .event(UpdateStatusNonSerialItemRequest.EventEnum.ITEM_RECEIVED_FROM_STORE)
                        .eventKey(UpdateStatusNonSerialItemRequest.EventKeyEnum.SHIPMENT_ID)
                        .eventValue(storeShipment.getTrackingNumber() + "/" + storeShipment.getStoreShipmentId());

                    var stockMoveResponse = stockServiceFacade.updateNonSerialStatus(updateRequest);
                    if (stockMoveResponse.getResult() != UpdateItemResponse.ResultEnum.SUCCESS) {
                        throw new InputErrorException("Failed to move item to new store: " + stockMoveResponse.getMessage());
                    }
                }

            }
        } catch (HttpClientErrorException e) {
            throw new InputErrorException(FAILED_TO_ADD_ITEM_TO_STOCK + e.getMessage());
        }
    }

    private ScannedItem getScannedItem(final ItemDetails irisItem) {
        return ScannedItem.builder()
            .itemNumber(irisItem.getItemNumber())
            .productType(irisItem.getProductType())
            .ean(irisItem.getEan())
            .serialDetailsType(SerialDetailsType.valueOf(irisItem.getItemSerialType().name()))
            .manufacturer(irisItem.getManufacturer())
            .description(irisItem.getDescription())
            .build();
    }

    public StoreShipment getStoreShipment(final String trackingNumber) throws InputErrorException {

        var shipment = shipmentRepository.findShipmentByTrackingNumber(trackingNumber);

        if (shipment != null) {
            return getStoreShipment(shipment);
        }
        throw new InputErrorException("Found no shipment with trackingNumber " + trackingNumber);
    }

    public StoreShipmentsResponse getStoreShipmentsHistory(final String trackingId,
                                                           final Integer storeId,
                                                           final StoreShipmentStatus status,
                                                           final LocalDate fromDate,
                                                           final LocalDate toDate,
                                                           final Integer page,
                                                           final Integer size) {
        final var pageable = PageRequest.of(page, size, Sort.by("id").ascending());

        final var shipmentsPage = shipmentRepository.getShipmentList(storeId, status, fromDate, toDate, pageable);

        return StoreShipmentsResponse.builder()
            .trackingId(trackingId)
            .result(Result.SUCCESS)
            .message("Returning shipment history")
            .shipments(shipmentsPage.getContent().stream().map(this::getStoreShipment).toList())
            .totalShipmentsCount(shipmentsPage.getTotalElements())
            .build();
    }

    public List<StoreShipment> getStoreShipments(final Integer fromStoreId, final Integer storeId) {

        final var statuses = List.of(
            StoreShipmentStatus.CREATED,
            StoreShipmentStatus.UNPACKING,
            StoreShipmentStatus.WAITING_FOR_PICKUP,
            StoreShipmentStatus.IN_TRANSIT,
            StoreShipmentStatus.NEW
        );

        final var shipmentStatuses = List.of(
            StoreShipmentStatus.CREATED,
            StoreShipmentStatus.DELIVERED,
            StoreShipmentStatus.UNPACKING,
            StoreShipmentStatus.WAITING_FOR_PICKUP,
            StoreShipmentStatus.IN_TRANSIT,
            StoreShipmentStatus.NEW
        );

        List<Shipment> shipments;
        if (fromStoreId != null) {
            shipments = shipmentRepository.findShipmentsBySenderStoreIdAndStatusIsIn(fromStoreId, statuses);
        } else if (storeId != null) {
            shipments = shipmentRepository.findShipmentsByStoreIdAndStatusIsIn(storeId, shipmentStatuses);
        } else {
            shipments = shipmentRepository.findByStatusNotIn(
                List.of(StoreShipmentStatus.COMPLETED, StoreShipmentStatus.DELIVERED));
        }

        final var shipmentResponse = new ArrayList<StoreShipment>();
        for (final Shipment shipment : shipments) {
            shipmentResponse.add(getStoreShipment(shipment));
        }

        return shipmentResponse;
    }

    private StoreShipment getStoreShipment(final Shipment shipment) {
        final var items = new ArrayList<StoreShipmentItem>();

        if (shipment.getType() == ShipmentType.FROM_WAREHOUSE) {
            addExpectedStockItemToShipmentList(items, shipment.getStoreOrderItemShipments());
        } else {
            addExpectedStoreTransferItemToShipmentList(items, shipment.getStoreTransferItems());
        }

        if (shipment.getType() == ShipmentType.FROM_STORE || shipment.getType() == ShipmentType.FROM_WAREHOUSE) {
            addUnexpectedStockItemsToShipmentList(items, shipment.getUnexpectedShipmentItems());
        }

        var builder = StoreShipment.builder()
            .storeShipmentId(shipment.getId())
            .courier(shipment.getCourier())
            .pickupTime(shipment.getPickupTime())
            .type(shipment.getType())
            .storeId(shipment.getStoreId())
            .shipmentAddress(shipment.getShipmentAddress())
            .createdDate(shipment.getCreatedAt())
            .expectedDeliveryDate(shipment.getExpectedDeliveryDate())
            .handledBy(shipment.getHandledBy())
            .status(shipment.getStatus())
            .items(items)
            .nonSpecificItems(shipment.getNonSpecificItems())
            .trackingNumber(shipment.getTrackingNumber());

        if (shipment.getType() == ShipmentType.FROM_WAREHOUSE) {
            var store = storeServiceFacade.getStore(shipment.getStoreId()).orElseThrow();

            builder.senderWarehouseId(1)
                .recipient(store.getName())
                .sender(WAREHOUSE_NAME);

        } else {
            var senderStore = storeServiceFacade.getStore(shipment.getSenderStoreId()).orElseThrow();
            builder.senderStoreId(shipment.getSenderStoreId())
                .sender(senderStore.getName());

            if (shipment.getType() == ShipmentType.TO_WAREHOUSE) {
                if (shipment.getShipmentAddress() != null) {
                    builder.recipient(shipment.getShipmentAddress().getName());
                } else {
                    builder.recipient(WAREHOUSE_NAME);
                }
            } else {
                var store = storeServiceFacade.getStore(shipment.getStoreId()).orElseThrow();
                builder.recipient(store.getName());
            }
        }

        return builder.build();
    }

    public Shipment updateShipmentStatus(final String trackingNumber) {
        final var shipment = shipmentRepository.findShipmentByTrackingNumber(trackingNumber);
        if (shipment != null && shipment.getStatus() != StoreShipmentStatus.UNPACKING) {
            if (shipment.getType() == ShipmentType.FROM_WAREHOUSE) {
                updateWarehouseShipmentStatus(shipment);
            } else {
                updateStoreShipmentStatus(shipment);
            }
        }
        return shipment;
    }

    private void updateStoreShipmentStatus(Shipment shipment) {
        final var shippedItems = shipment.getStoreTransferItems();
        final var unpacking = shippedItems.stream().anyMatch(item -> item.getReceivedQuantity() != null && item.getReceivedQuantity() >= 1 && shipment.getStatus() != StoreShipmentStatus.COMPLETED);
        if (unpacking) {
            shipment.setStatus(StoreShipmentStatus.UNPACKING);
        }
        if (shippedItems.stream().allMatch(item -> item.getReceivedQuantity() != null && item.getReceivedQuantity() >= item.getQuantity())) {
            shipment.setStatus(StoreShipmentStatus.COMPLETED);
        }
        shipmentRepository.save(shipment);
    }

    private void updateWarehouseShipmentStatus(Shipment shipment) {
        final var shippedItems = shipment.getStoreOrderItemShipments();
        final var unpacking = shippedItems.stream().anyMatch(item -> item.getReceivedQuantity() != null && item.getReceivedQuantity() >= 1 && shipment.getStatus() != StoreShipmentStatus.COMPLETED);
        if (unpacking) {
            shipment.setStatus(StoreShipmentStatus.UNPACKING);
        }
        if (shippedItems.stream().allMatch(item -> item.getReceivedQuantity() != null && item.getReceivedQuantity() >= item.getQuantity())) {
            shipment.setStatus(StoreShipmentStatus.COMPLETED);
        }
        shipmentRepository.save(shipment);
    }

    private void addUnexpectedStockItemsToShipmentList(final List<StoreShipmentItem> items, final List<UnexpectedShipmentItem> unexpectedItems) {
        for (UnexpectedShipmentItem unexpectedItem : unexpectedItems) {
            var itemNumber = unexpectedItem.getItemNumber();
            var irisItem = stockServiceFacade.getItemDetailsByItemNumber(itemNumber);

            if (irisItem.isPresent()) {
                var item = irisItem.get();

                List<SerialDetails> receivedDetails = unexpectedItem.getReceivedSerialNumbers() != null ? unexpectedItem.getReceivedSerialNumbers().stream()
                    .map(serialNumber -> getSerialDetails(serialNumber, item.getItemNumber())).toList() : Collections.emptyList();
                int receivedQuantity = unexpectedItem.getReceivedQuantity() != null ? unexpectedItem.getReceivedQuantity() : 0;

                var serialType = receivedDetails.isEmpty() ? SerialDetailsType.NONE : receivedDetails.get(0).getType();

                items.add(StoreShipmentItem.builder()
                    .id(unexpectedItem.getId())
                    .itemNumber(item.getItemNumber())
                    .ean(item.getEan())
                    .manufacturer(irisItem.get().getManufacturer())
                    .description(item.getDescription())
                    .productType(item.getProductType())
                    .expectedQuantity(0)
                    .receivedQuantity(receivedQuantity)
                    .expectedSerialDetails(Collections.emptyList())
                    .receivedSerialDetails(receivedDetails)
                    .serialType(serialType)
                    .sendTo(Destination.UNEXPECTED)
                    .build());
            }
        }
    }

    private void addExpectedStoreTransferItemToShipmentList(final List<StoreShipmentItem> items, final List<StoreTransferItem> storeTransferItems) {
        for (var storeTransferItem : storeTransferItems) {
            var itemNumber = storeTransferItem.getItemNumber();
            var irisItem = stockServiceFacade.getItemDetailsByItemNumber(itemNumber);

            if (irisItem.isPresent()) {
                var item = irisItem.get();

                var expectedDetails = storeTransferItem.getSerialNumbers().stream()
                    .map(serialNumber -> getSerialDetails(serialNumber, item.getItemNumber())).toList();

                var receivedDetails = storeTransferItem.getReceivedSerialNumbers().stream()
                    .map(serialNumber -> getSerialDetails(serialNumber, item.getItemNumber())).toList();

                int receivedQuantity = storeTransferItem.getReceivedQuantity() != null ? storeTransferItem.getReceivedQuantity() : 0;

                var sendTo = getDestination(expectedDetails, receivedQuantity, item.getDescription());

                var serialType = expectedDetails.isEmpty() ? SerialDetailsType.NONE : expectedDetails.get(0).getType();

                items.add(StoreShipmentItem.builder()
                    .id(storeTransferItem.getId())
                    .itemNumber(item.getItemNumber())
                    .ean(item.getEan())
                    .manufacturer(irisItem.get().getManufacturer())
                    .description(item.getDescription())
                    .productType(item.getProductType())
                    .expectedQuantity(storeTransferItem.getQuantity())
                    .receivedQuantity(receivedQuantity)
                    .expectedSerialDetails(expectedDetails)
                    .receivedSerialDetails(receivedDetails)
                    .serialType(serialType)
                    .sendTo(sendTo)
                    .build());
            }
        }
    }

    private void addExpectedStockItemToShipmentList(final List<StoreShipmentItem> items, final List<StoreOrderItemShipment> shippedItems) {

        for (StoreOrderItemShipment storeOrderItemShipment : shippedItems) {
            var irisOrderId = storeOrderItemShipment.getStoreOrderItem().getStoreOrder().getRequisitionNumber();
            var itemNumber = storeOrderItemShipment.getStoreOrderItem().getItemNumber();
            var irisItem = stockServiceFacade.getItemDetailsByItemNumber(itemNumber);

            if (irisItem.isPresent()) {
                var item = irisItem.get();

                var expectedDetails = storeOrderItemShipment.getSerialNumbers().stream()
                    .map(serialNumber -> getSerialDetails(serialNumber, item.getItemNumber())).toList();

                var receivedDetails = storeOrderItemShipment.getReceivedSerialNumbers().stream()
                    .map(serialNumber -> getSerialDetails(serialNumber, item.getItemNumber())).toList();

                int receivedQuantity = storeOrderItemShipment.getReceivedQuantity() != null ? storeOrderItemShipment.getReceivedQuantity() : 0;

                var sendTo = getDestination(expectedDetails, receivedQuantity, item.getDescription());

                var serialType = expectedDetails.isEmpty() ? SerialDetailsType.NONE : expectedDetails.get(0).getType();

                items.add(StoreShipmentItem.builder()
                    .id(storeOrderItemShipment.getId())
                    .irisOrderId(irisOrderId)
                    .storeOrderId(storeOrderItemShipment.getStoreOrderItem().getStoreOrder().getReference())
                    .itemNumber(item.getItemNumber())
                    .ean(item.getEan())
                    .manufacturer(irisItem.get().getManufacturer())
                    .description(item.getDescription())
                    .productType(item.getProductType())
                    .expectedQuantity(storeOrderItemShipment.getQuantity() != null ? storeOrderItemShipment.getQuantity() : 0)
                    .receivedQuantity(receivedQuantity)
                    .expectedSerialDetails(expectedDetails)
                    .receivedSerialDetails(receivedDetails)
                    .serialType(serialType)
                    .sendTo(sendTo)
                    .build());
            }
        }
    }

    @Nullable
    private static Destination getDestination(final List<SerialDetails> expectedDetails, final int receivedQuantity, final String description) {
        Destination sendTo = null;
        if (receivedQuantity > 0) {
            if (description.toLowerCase().contains("demo")) {
                sendTo = Destination.DEMO;
            } else if (expectedDetails.isEmpty()) {
                sendTo = Destination.DISPLAY;
            } else {
                sendTo = Destination.STOCK;
            }
        }
        return sendTo;
    }

    @NotNull
    private static Destination getDestination(@NotNull final SerialDetailsType serialType, @NotNull final String description) {
        if (description.toLowerCase().contains("demo")) {
            return Destination.DEMO;
        }
        return serialType == SerialDetailsType.NONE ? Destination.DISPLAY : Destination.STOCK;
    }

    @NotNull
    private SerialDetails getSerialDetails(@NotNull String serialNumber, @NotNull String itemNumber) {
        return SerialDetails.builder()
            .type(SerialDetailsType.valueOf(stockServiceFacade.getItemSerialType(itemNumber).name()))
            .value(serialNumber)
            .build();
    }

    public ScanItemResponse scanItemWithRetry(String identifier) {
        var result = stockServiceFacade.scanItem(identifier);
        if (result == null && (identifier.contains("/") || identifier.contains("-"))) {
            char replacementChar = identifier.contains("/") ? '-' : '/';
            String modifiedIdentifier = modifyIdentifier(identifier, replacementChar);
            result = stockServiceFacade.scanItem(modifiedIdentifier);
        }
        return result;
    }

    public static String modifyIdentifier(String identifier, char replacement) {
        return identifier.replace('/', replacement)
            .replace('-', replacement);
    }
}
