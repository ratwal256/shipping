package dk.nuuday.smrbo.shipping.services;

import dk.nuuday.smrbo.events.ShipmentStatusSubscriptionRequest;
import dk.nuuday.smrbo.model.postnord.BookingResponse;
import dk.nuuday.smrbo.model.stock.Item;
import dk.nuuday.smrbo.model.stock.ReturnItemsRequest;
import dk.nuuday.smrbo.model.stock.SerialDetail;
import dk.nuuday.smrbo.model.stock.UnitDetails;
import dk.nuuday.smrbo.model.stock.UpdateSerialItemRequest;
import dk.nuuday.smrbo.model.stock.UpdateStatusNonSerialItemRequest;
import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.platform.rest.security.AuthenticationService;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.entities.CreateShipment;
import dk.nuuday.smrbo.shipping.entities.CreateShipmentItem;
import dk.nuuday.smrbo.shipping.entities.CreateShipmentNonSpecificItem;
import dk.nuuday.smrbo.shipping.entities.Shipment;
import dk.nuuday.smrbo.shipping.entities.ShipmentAddress;
import dk.nuuday.smrbo.shipping.entities.StoreTransferItem;
import dk.nuuday.smrbo.shipping.model.ShipmentType;
import dk.nuuday.smrbo.shipping.model.shipment.address.DeliveryNote;
import dk.nuuday.smrbo.shipping.model.shipment.create.AddToCreateShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.create.Courier;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentDetails;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentItemDetails;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentNonSpecificItemDetails;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentResponse;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentScanResult;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentType;
import dk.nuuday.smrbo.shipping.model.shipment.create.NonSpecificItem;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import dk.nuuday.smrbo.shipping.repositories.CreateShipmentItemRepository;
import dk.nuuday.smrbo.shipping.repositories.CreateShipmentNonSpecificItemRepository;
import dk.nuuday.smrbo.shipping.repositories.CreateShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.ShipmentAddressRepository;
import dk.nuuday.smrbo.shipping.repositories.ShipmentRepository;
import dk.nuuday.smrbo.shipping.repositories.StoreTransferItemRepository;
import dk.nuuday.smrbo.shipping.services.events.EventPublisherService;
import dk.nuuday.smrbo.shipping.services.facade.PostNordServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StockServiceFacade;
import dk.nuuday.smrbo.shipping.services.facade.StoreServiceFacade;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

import static dk.nuuday.smrbo.model.stock.ScanItemResponse.ScanResultEnum.SCAN_IMEI_NO;
import static dk.nuuday.smrbo.model.stock.ScanItemResponse.ScanResultEnum.SCAN_SERIAL_NO;
import static dk.nuuday.smrbo.model.stock.ScanItemResponse.ScanResultEnum.UNKNOWN_IMEI;
import static dk.nuuday.smrbo.model.stock.ScanItemResponse.ScanResultEnum.UNKNOWN_ITEM;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import java.awt.image.BufferedImage;

@Service
@Slf4j
@RequiredArgsConstructor
public class CreateShipmentService {
    private final ItemsPendingShipmentService itemsPendingShipmentService;
    private final StoreServiceFacade storeServiceFacade;
    private final StockServiceFacade stockServiceFacade;
    private final CreateShipmentRepository createShipmentRepository;
    private final AuthenticationService authenticationService;
    private final Tracer tracer;
    private final CreateShipmentItemRepository createShipmentItemRepository;
    private final ShipmentAddressRepository shipmentAddressRepository;
    private final PostNordServiceFacade postNordServiceFacade;
    private final ShipmentRepository shipmentRepository;
    private final StoreTransferItemRepository storeTransferItemRepository;
    private final FrontendNotifierService frontendNotifierService;
    private final Random random = new Random();
    private final CreateShipmentNonSpecificItemRepository createShipmentNonSpecificItemRepository;
    private final EventPublisherService eventPublisherService;
    private final StoreShipmentService storeShipmentService;

    public CreateShipmentDetails getCurrentStoreShipment(@Nonnull final Integer storeId,
                                                         @Nullable final String itemGroup,
                                                         @Nullable final ReturnItemsRequest.ReturnReasonEnum reason,
                                                         @Nullable final CreateShipmentType type) throws InputErrorException {

        final var store = storeServiceFacade.getStore(storeId);
        if (store.isEmpty()) {
            throw new InputErrorException("Unknown store id: " + storeId);
        }

        final var createShipment = getActiveCreateShipment(storeId, type);

        final var recipientName = getRecipientName(createShipment);

        final var shipmentDetails = CreateShipmentDetails.builder()
            .storeId(storeId)
            .status(StoreShipmentStatus.NEW)
            .recipientName(recipientName)
            .recipientLocationId(createShipment.getRecipientLocationId())
            .recipientStoreId(createShipment.getRecipientStoreId())
            .weight(createShipment.getWeight())
            .pickupTime(createShipment.getPickupTime())
            .trackingNumber(createShipment.getTrackingNumber())
            .courier(createShipment.getCourier())
            .handledBy(createShipment.getHandledBy())
            .type(createShipment.getType())
            .build();

        if (createShipment.getType() == CreateShipmentType.SPECIFIC_ITEMS) {
            final var items = getCreateShipmentItemDetails(storeId, itemGroup, reason, createShipment);

            shipmentDetails.setItemsPending(items.size());
            shipmentDetails.setItems(items);
            shipmentDetails.setItemsAdded(createShipment.getItems().size());

        } else {

            final var nonSpecificItems = createShipment.getNonSpecificItems().stream()
                .map(item -> CreateShipmentNonSpecificItemDetails.builder()
                    .id(item.getId())
                    .itemType(item.getItemType())
                    .description(item.getDescription())
                    .quantity(item.getQuantity())
                    .build())
                .toList();

            shipmentDetails.setNonSpecificItems(nonSpecificItems);

            var quantity = nonSpecificItems.stream().mapToInt(CreateShipmentNonSpecificItemDetails::getQuantity).sum();
            shipmentDetails.setItemsAdded(quantity);
        }

        return shipmentDetails;
    }

    @NotNull
    private List<CreateShipmentItemDetails> getCreateShipmentItemDetails(@NotNull final Integer storeId,
                                                                         @Nullable final String itemGroup,
                                                                         @Nullable final ReturnItemsRequest.ReturnReasonEnum reason,
                                                                         @NotNull final CreateShipment createShipment) throws InputErrorException {

        final var itemsPendingShipment = itemsPendingShipmentService.getItemsPendingShipment(storeId, itemGroup, 0, 100);

        final var items = itemsPendingShipment.stream().map(item -> CreateShipmentItemDetails.builder()
                .itemNumber(item.getItemNumber())
                .description(item.getDescription())
                .serialDetails(item.getSerialDetails())
                .ean(item.getEan())
                .reason(item.getReturnReason())
                .stockItemId(item.getStockItemId())
                .build())
            .filter(item -> reason == null || reason.equals(item.getReason()))
            .collect(Collectors.toList()); // Must be mutable

        for (var item : createShipment.getItems()) {
            final var shipmentItem = items.stream()
                .filter(i -> i.getItemNumber().equals(item.getItemNumber()) &&
                             i.getId() == null &&
                             (i.getSerialDetails() == null || item.getSerialNumber().equals(i.getSerialDetails().getValue())))
                .findFirst();

            if (shipmentItem.isPresent()) {
                shipmentItem.get().setId(item.getId());
            } else {
                final var itemDetails = stockServiceFacade.getItemDetailsByItemNumber(item.getItemNumber())
                    .orElseThrow(() -> new InputErrorException("Item with itemNumber " + item.getItemNumber() + " not found in stock"));

                final var newItem = CreateShipmentItemDetails.builder()
                    .itemNumber(item.getItemNumber())
                    .description(itemDetails.getDescription())
                    .serialDetails(new SerialDetail()
                        .type(SerialDetail.TypeEnum.valueOf(itemDetails.getItemSerialType().toString()))
                        .value(item.getSerialNumber()))
                    .ean(itemDetails.getEan())
                    .id(item.getId())
                    .build();
                items.add(newItem);
            }
        }
        return items;
    }

    @NotNull
    private CreateShipment getActiveCreateShipment(@NotNull Integer storeId) {
        return getActiveCreateShipment(storeId, null);
    }

    @NotNull
    private CreateShipment getActiveCreateShipment(@NotNull Integer storeId, @Nullable CreateShipmentType type) {
        log.info("Getting active create shipment for storeId {} and type {}", storeId, type);
        // In case two create shipments somehow got created at the same time, we only want to use the first one
        final var createShipments = createShipmentRepository.findActiveCreateShipment(storeId, authenticationService.getLoggedInUsername());
        final var createShipment = !createShipments.isEmpty() ?
            createShipments.getFirst() :
            CreateShipment.builder()
                .storeId(storeId)
                .type(type)
                .build();

        if (type != null) {
            createShipment.setType(type);
            if (type == CreateShipmentType.NON_SPECIFIC_ITEMS) {
                var shipmentAddress = shipmentAddressRepository.findAllByDeliveryNote(DeliveryNote.NON_SPECIFIC);
                if (!shipmentAddress.isEmpty()) {
                    createShipment.setRecipientLocationId(shipmentAddress.getFirst().getId());
                }
            }
        }

        return createShipmentRepository.save(createShipment);
    }

    private String getRecipientName(final CreateShipment createShipment) {
        if (createShipment.getRecipientStoreId() != null) {
            final var optionalStore = storeServiceFacade.getStore(createShipment.getRecipientStoreId());
            if (optionalStore.isPresent()) {
                final var store = optionalStore.get();
                return store.getName();
            }
        } else if (createShipment.getRecipientLocationId() != null) {
            final var address = shipmentAddressRepository.findById(createShipment.getRecipientLocationId());
            if (address.isPresent()) {
                return address.get().getName();
            }
        }
        return null;
    }

    public CreateShipmentResponse addNonSpecificItemToShipment(@Nonnull Integer storeId, @Nonnull NonSpecificItem item) throws InputErrorException {

        final var createShipment = getActiveCreateShipment(storeId);

        if (createShipment.getType() != CreateShipmentType.NON_SPECIFIC_ITEMS) {
            throw new InputErrorException("Shipment type must be NON_SPECIFIC_ITEMS to add non specific items");
        }

        final var createShipmentNonSpecificItem = CreateShipmentNonSpecificItem.builder()
            .createShipment(createShipment)
            .itemType(item.getItemType())
            .description(item.getDescription())
            .quantity(1)
            .build();
        createShipment.getNonSpecificItems().add(createShipmentNonSpecificItem);
        createShipmentNonSpecificItemRepository.save(createShipmentNonSpecificItem);

        return CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(getCurrentStoreShipment(storeId, null, null, null))
            .message("Item added to shipment")
            .trackingId(getTrackingId())
            .build();
    }

    public CreateShipmentResponse updateNonSpecificItemInShipment(Integer storeId, Long id, Integer quantity) throws InputErrorException {
        final var createShipment = getActiveCreateShipment(storeId);

        if (createShipment.getType() != CreateShipmentType.NON_SPECIFIC_ITEMS) {
            throw new InputErrorException("Shipment type must be NON_SPECIFIC_ITEMS to add non specific items");
        }

        final var item = createShipment.getNonSpecificItems().stream()
            .filter(i -> i.getId().equals(id))
            .findFirst()
            .orElseThrow(() -> new InputErrorException("No item found with id: " + id));

        if (quantity == 0) {
            createShipment.getNonSpecificItems().remove(item);
            createShipmentNonSpecificItemRepository.delete(item);
        } else {
            item.setQuantity(quantity);
            createShipmentNonSpecificItemRepository.save(item);
        }

        return CreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(getCurrentStoreShipment(storeId, null, null, null))
            .message("Item quantity updated on shipment")
            .trackingId(getTrackingId())
            .build();
    }

    public AddToCreateShipmentResponse addItemToShipment(@Nonnull final Integer storeId, @Nonnull final String identifier) throws InputErrorException {
        final var shipmentDetails = getCurrentStoreShipment(storeId, null, null, null);
        var existingItem = createShipmentItemRepository.findBySerialNumber(identifier);
        if (shipmentDetails.getType() != CreateShipmentType.SPECIFIC_ITEMS) {
            throw new InputErrorException("Shipment type must be SPECIFIC_ITEMS to add items via identifier");
        }

        final var itemScanResult = stockServiceFacade.scanItem(identifier);
        log.info("Result of item scan: {}", itemScanResult);

        // Check if the item is available in the store or not
        final var scannedUnit = itemScanResult != null ? itemScanResult.getUnitDetails() : null;
        if (scannedUnit != null && !storeId.equals(scannedUnit.getStoreId())) {
            log.warn("Identifier {} is in store {}, but shipment is for store {}", identifier, scannedUnit.getStoreId(), storeId);
            throw new InputErrorException("Item/identifier " + identifier + " is not available in store " + storeId);
        }

        if (existingItem.isPresent() && existingItem.get().getCreateShipment() != null) {
            var trackingNumber = existingItem.get().getCreateShipment().getTrackingNumber();
            var storeShipment = storeShipmentService.getStoreShipment(trackingNumber);

            if ((storeShipment.getStatus() != StoreShipmentStatus.COMPLETED &&
                storeShipment.getStatus() != StoreShipmentStatus.UNPACKING) &&
                itemScanResult.getUnitDetails() != null &&
                itemScanResult.getUnitDetails().getStatusType() != UnitDetails.StatusTypeEnum.SELLABLE &&
                itemScanResult.getUnitDetails().getStatusType() != UnitDetails.StatusTypeEnum.IMPERFECT &&
                itemScanResult.getUnitDetails().getStatusType() != UnitDetails.StatusTypeEnum.PENDING_SHIPMENT) {
                throw new InputErrorException("Item with identifier " + identifier + " already exists in the shipment for store " + storeId);
            }
        }
        if(itemScanResult !=null && itemScanResult.getUnitDetails() != null && itemScanResult.getUnitDetails().getRemoved() != null) {
            throw new InputErrorException("Item is not in stock.");
        }
        final var unsuccessfulScans = List.of(SCAN_IMEI_NO, SCAN_SERIAL_NO, UNKNOWN_ITEM, UNKNOWN_IMEI);
        if (unsuccessfulScans.contains(itemScanResult.getScanResult()) || itemScanResult.getItemDetails() == null) {
            log.info("Returning unsuccessful scan result: {}", itemScanResult.getScanResult());
            return AddToCreateShipmentResponse.builder()
                .result(Result.INPUT_ERROR)
                .scanResult(CreateShipmentScanResult.valueOf(itemScanResult.getScanResult().name()))
                .details(shipmentDetails)
                .message(itemScanResult.getMessage())
                .trackingId(getTrackingId())
                .build();
        }

        if (itemScanResult.getUnitDetails() != null) {
            log.info("Scanned item has unit details, adding to shipment");

            var shipmentItem = shipmentDetails.getItems().stream()
                .filter(item -> item.getItemNumber().equals(itemScanResult.getItemDetails().getItemNumber()) && item.getSerialDetails().getValue().equals(identifier))
                .findFirst();

            if (shipmentItem.isPresent()) {
                if (shipmentItem.get().getId() != null) {
                    throw new InputErrorException("Item with itemNumber " + itemScanResult.getItemDetails().getItemNumber() + " and serial number " + identifier + " already added to shipment");
                }

                addItemNumberToCreateShipment(storeId, shipmentItem.get());
            } else {
                final CreateShipmentItemDetails item = CreateShipmentItemDetails.builder()
                    .itemNumber(itemScanResult.getItemDetails().getItemNumber())
                    .description(itemScanResult.getItemDetails().getDescription())
                    .serialDetails(itemScanResult.getUnitDetails().getSerialDetail())
                    .ean(itemScanResult.getItemDetails().getEan())
                    .stockItemId(itemScanResult.getUnitDetails().getStockItemId())
                    .build();
                addItemNumberToCreateShipment(storeId, item);
                final var updatedItems = new ArrayList<>(shipmentDetails.getItems());
                updatedItems.add(item);
                shipmentDetails.setItems(updatedItems);
            }

        } else {
            log.info("Scanned item is not a unit, looking in pending items");

            var shipmentItem = shipmentDetails.getItems().stream()
                .filter(item -> item.getItemNumber().equals(itemScanResult.getItemDetails().getItemNumber()) && item.getId() == null)
                .findFirst();

            if (shipmentItem.isEmpty()) {

                final var sellableItems = stockServiceFacade.getLocalStoreItems(itemScanResult.getItemDetails().getItemNumber(), storeId, UnitDetails.StatusTypeEnum.SELLABLE);
                if (sellableItems.isEmpty()) {
                    return AddToCreateShipmentResponse.builder()
                        .result(Result.INPUT_ERROR)
                        .scanResult(CreateShipmentScanResult.ITEM_NOT_PENDING_SHIPMENT)
                        .details(shipmentDetails)
                        .message("Item with itemNumber " + itemScanResult.getItemDetails().getItemNumber() + " not found in shipment")
                        .trackingId(getTrackingId())
                        .build();
                }

                final var item = sellableItems.getFirst();
                stockServiceFacade.updateNonSerialStatus(new UpdateStatusNonSerialItemRequest()
                    .event(UpdateStatusNonSerialItemRequest.EventEnum.OTHER_EVENTS)
                    .itemCount(1)
                    .fromStatus(UpdateStatusNonSerialItemRequest.FromStatusEnum.SELLABLE)
                    .toStatus(UpdateStatusNonSerialItemRequest.ToStatusEnum.PENDING_SHIPMENT)
                    .itemNumber(item.getItemNumber())
                    .eventKey(UpdateStatusNonSerialItemRequest.EventKeyEnum.COMMENT)
                    .eventValue("Adding to shipment")
                    .storeId(storeId));

                final CreateShipmentItemDetails itemDetails = CreateShipmentItemDetails.builder()
                    .itemNumber(item.getItemNumber())
                    .description(itemScanResult.getItemDetails().getDescription())
                    .serialDetails(new SerialDetail().type(SerialDetail.TypeEnum.NONE))
                    .ean(itemScanResult.getItemDetails().getEan())
                    .stockItemId(item.getStockItemId())
                    .build();
                addItemNumberToCreateShipment(storeId, itemDetails);
                final var updatedItems = new ArrayList<>(shipmentDetails.getItems());
                updatedItems.add(itemDetails);
                shipmentDetails.setItems(updatedItems);

            } else {
                addItemNumberToCreateShipment(storeId, shipmentItem.get());
            }
        }

        shipmentDetails.setItemsAdded(shipmentDetails.getItemsAdded() + 1);

        return AddToCreateShipmentResponse.builder()
            .result(Result.SUCCESS)
            .details(shipmentDetails)
            .message("Item added to shipment")
            .trackingId(getTrackingId())
            .build();
    }

    private void addItemNumberToCreateShipment(@Nonnull final Integer storeId,
                                               @Nonnull final CreateShipmentItemDetails shipmentItem) {

        final var createShipment = getActiveCreateShipment(storeId);

        final var createShipmentItem = CreateShipmentItem.builder()
            .createShipment(createShipment)
            .itemNumber(shipmentItem.getItemNumber())
            .serialNumber(shipmentItem.getSerialDetails() != null ? shipmentItem.getSerialDetails().getValue() : null)
            .createShipment(createShipment)
            .build();
        createShipment.getItems().add(createShipmentItem);
        createShipmentItemRepository.save(createShipmentItem);

        shipmentItem.setId(createShipmentItem.getId());

        log.info("Created shipment item: {}", createShipmentItem);
    }

    public CreateShipmentDetails removeItemFromShipment(final Integer storeId, final Long id) throws InputErrorException {
        final var shipmentDetails = getCurrentStoreShipment(storeId, null, null, null);

        if (shipmentDetails.getType() != CreateShipmentType.SPECIFIC_ITEMS) {
            throw new InputErrorException("Shipment type must be SPECIFIC_ITEMS to remove items via id");
        }

        final var createShipment = getActiveCreateShipment(storeId);

        final var createShipmentItem = createShipment.getItems().stream()
            .filter(item -> item.getId().equals(id))
            .findFirst()
            .orElseThrow(() -> new InputErrorException("No item found with id: " + id));

        createShipment.getItems().remove(createShipmentItem);
        createShipmentItemRepository.delete(createShipmentItem);

        shipmentDetails.getItems().stream().filter(item -> item.getId() != null && id.equals(item.getId()))
            .findFirst().ifPresent(item -> item.setId(null));

        return shipmentDetails;
    }

    public CreateShipmentDetails setRecipientOnShipment(@Nonnull Integer storeId,
                                                        @Nullable final Integer recipientStoreId,
                                                        @Nullable final Long recipientLocationId) throws InputErrorException {

        if (recipientStoreId == null && recipientLocationId == null) {
            throw new InputErrorException("Either recipientStoreId or recipientLocationId must be set");
        }

        if (recipientStoreId != null && recipientLocationId != null) {
            throw new InputErrorException("Only one of recipientStoreId or recipientLocationId must be set");
        }

        final var shipmentDetails = getCurrentStoreShipment(storeId, null, null, null);

        final var createShipment = getActiveCreateShipment(storeId);

        if (recipientStoreId != null) {
            final var recipientStore = storeServiceFacade.getStore(recipientStoreId)
                .orElseThrow(() -> new InputErrorException("No store found with id: " + recipientStoreId));

            createShipment.setRecipientStoreId(recipientStore.getAoId());
            createShipment.setRecipientLocationId(null);
            shipmentDetails.setRecipientName(recipientStore.getName());
        } else {
            final var recipientLocation = shipmentAddressRepository.findById(recipientLocationId)
                .orElseThrow(() -> new InputErrorException("No location found with id: " + recipientLocationId));

            createShipment.setRecipientStoreId(null);
            createShipment.setRecipientLocationId(recipientLocation.getId());
            shipmentDetails.setRecipientName(recipientLocation.getName());
        }
        shipmentDetails.setRecipientLocationId(createShipment.getRecipientLocationId());
        shipmentDetails.setRecipientStoreId(createShipment.getRecipientStoreId());

        createShipmentRepository.save(createShipment);

        return shipmentDetails;
    }

    public CreateShipmentDetails setEarliestPickupTime(@Nonnull final Integer storeId, final LocalDateTime earliestPickupTime) throws InputErrorException {

        final var shipmentDetails = getCurrentStoreShipment(storeId, null, null, null);

        final var createShipment = getActiveCreateShipment(storeId);

        createShipment.setPickupTime(earliestPickupTime);
        shipmentDetails.setPickupTime(earliestPickupTime);
        createShipmentRepository.save(createShipment);

        return shipmentDetails;
    }

    public CreateShipmentDetails setPackageWeight(@Nonnull final Integer storeId, @Nonnull final Integer weight) throws InputErrorException {

        final var shipmentDetails = getCurrentStoreShipment(storeId, null, null, null);

        final var createShipment = getActiveCreateShipment(storeId);

        createShipment.setWeight(weight);
        shipmentDetails.setWeight(weight);
        createShipmentRepository.save(createShipment);

        return shipmentDetails;
    }

    public CreateShipmentDetails setCourier(@Nonnull final Integer storeId, @Nonnull final Courier courier, @Nullable final String handledBy) throws InputErrorException {
        final var shipmentDetails = getCurrentStoreShipment(storeId, null, null, null);

        final var createShipment = getActiveCreateShipment(storeId);

        createShipment.setCourier(courier);
        shipmentDetails.setCourier(courier);
        createShipment.setHandledBy(handledBy);
        shipmentDetails.setHandledBy(handledBy);
        createShipmentRepository.save(createShipment);

        return shipmentDetails;
    }

    public void setShipmentStatus(@Nonnull Integer storeId, @Nonnull StoreShipmentStatus status, String trackingNumber) {

        if (status == StoreShipmentStatus.WAITING_FOR_PICKUP) {
            final var createShipment = createShipmentRepository.findByTrackingNumber(trackingNumber);
            if (createShipment.isPresent()) {
                createShipment.get().setCompletedAt(LocalDateTime.now());
                createShipmentRepository.save(createShipment.get());
            }

            final var shipment = shipmentRepository.findShipmentByTrackingNumber(trackingNumber);
            if (shipment.getStatus() != StoreShipmentStatus.DELIVERED) {
                shipment.setStatus(status);
                shipmentRepository.save(shipment);
            }

            frontendNotifierService.sendWorkTasksNotification(storeId);
        }
    }

    public CreateShipmentDetails createStoreShipment(@Nonnull final Integer storeId) throws InputErrorException, InternalErrorException {
        final var shipmentDetails = getCurrentStoreShipment(storeId, null, null, null);

        final var senderStore = validateIfCreateShipmentIsReady(shipmentDetails);

        final Optional<StoreDetails> recipientStore = shipmentDetails.getRecipientStoreId() != null
            ? storeServiceFacade.getStore(shipmentDetails.getRecipientStoreId())
            : Optional.empty();

        final Optional<ShipmentAddress> recipientLocation = shipmentDetails.getRecipientLocationId() != null
            ? shipmentAddressRepository.findById(shipmentDetails.getRecipientLocationId())
            : Optional.empty();

        final var createShipment = getActiveCreateShipment(storeId);

        if (createShipment.getCourier() == Courier.POSTNORD) {
            log.info("Creating PostNord shipment");
            final var bookingResult = postNordServiceFacade.bookShipment(senderStore, recipientStore, recipientLocation);

            bookingResult.getPostNordBookingResponse().getLabelPrintout().stream().filter(label -> label.getPrintout().getType().equals("LABEL"))
                .findFirst().ifPresent(label -> createShipment.setTrackingLabel(label.getPrintout().getData()));

            BookingResponse bookingResponse = bookingResult.getPostNordBookingResponse().getBookingResponse();
            final var trackingNumber = bookingResponse.getIdInformation().get(0).getIds().get(0).getValue();
            createShipment.setTrackingNumber(trackingNumber);
            createShipmentRepository.save(createShipment);

            eventPublisherService.subscribeToPostnordTrackAndTrace(ShipmentStatusSubscriptionRequest
                .builder()
                .trackingNumber(trackingNumber)
                .build());
            log.info("Subscribe to postnord service for tracking number {}", trackingNumber);

        } else {

            createShipment.setTrackingNumber(generateRandomTrackingNumber());
            createShipmentRepository.save(createShipment);
        }

        shipmentDetails.setTrackingNumber(createShipment.getTrackingNumber());

        final var shipment = Shipment.builder()
            .status(StoreShipmentStatus.NEW)
            .senderStoreId(createShipment.getStoreId())
            .trackingNumber(createShipment.getTrackingNumber())
            .shippedDate(LocalDate.now())
            .expectedDeliveryDate(LocalDate.now().plusDays(1))
            .pickupTime(createShipment.getPickupTime())
            .courier(createShipment.getCourier())
            .handledBy(createShipment.getHandledBy())
            .build();

        if (createShipment.getRecipientStoreId() != null) {
            shipment.setStoreId(createShipment.getRecipientStoreId());
            shipment.setType(ShipmentType.FROM_STORE);
        } else if (recipientLocation.isPresent()) {
            shipment.setShipmentAddress(recipientLocation.get());
            shipment.setType(ShipmentType.TO_WAREHOUSE);
        }
        shipmentRepository.save(shipment);

        if (createShipment.getType() == CreateShipmentType.SPECIFIC_ITEMS) {
            // Add the serialized items first
            final var serializedItems = createShipment.getItems().stream().filter(item -> item.getSerialNumber() != null).toList();
            for (var item : serializedItems) {
                addSerializedItemToStoreTransfer(item, shipment, createShipment, recipientLocation);
            }

            final var nonSerializedItems = createShipment.getItems().stream().filter(item -> item.getSerialNumber() == null).toList();
            final var itemNumberCount = nonSerializedItems.stream().collect(Collectors.groupingBy(CreateShipmentItem::getItemNumber, Collectors.counting()));

            for (final var itemQuantity : itemNumberCount.entrySet()) {
                final var itemNumber = itemQuantity.getKey();
                final var quantity = itemQuantity.getValue();

                addNonSerializedItemToStoreTransfer(storeId, createShipment, recipientLocation, itemNumber, quantity, shipment);
            }
        } else {
            createShipment.getNonSpecificItems().forEach(item -> item.setShipment(shipment));
            createShipmentNonSpecificItemRepository.saveAll(createShipment.getNonSpecificItems());
        }

        log.info("Shipment created with courier {} and trackingNumber {}", createShipment.getCourier(), createShipment.getTrackingNumber());

        return shipmentDetails;
    }

    private void addNonSerializedItemToStoreTransfer(@NotNull final Integer storeId,
                                                     @NotNull final CreateShipment createShipment,
                                                     @NotNull final Optional<ShipmentAddress> recipientLocation,
                                                     @NotNull final String itemNumber,
                                                     @NotNull final Long quantity,
                                                     @NotNull final Shipment shipment) {

        final var transferItem = StoreTransferItem.builder()
            .shipment(shipment)
            .itemNumber(itemNumber)
            .quantity(quantity.intValue())
            .build();

        storeTransferItemRepository.save(transferItem);

        UpdateStatusNonSerialItemRequest.ToStatusEnum newStatus;
        UpdateStatusNonSerialItemRequest.EventEnum event;
        if (createShipment.getRecipientStoreId() != null) {
            newStatus = UpdateStatusNonSerialItemRequest.ToStatusEnum.SENT_TO_OTHER_STORE;
            event = UpdateStatusNonSerialItemRequest.EventEnum.ITEM_SENT_TO_STORE;
        } else {
            newStatus = UpdateStatusNonSerialItemRequest.ToStatusEnum.RETURNED_TO_CENTRAL_STOCK;
            event = recipientLocation.map(shipmentAddress -> UpdateStatusNonSerialItemRequest.EventEnum.fromValue(shipmentAddress.getEvent().getValue()))
                .orElse(UpdateStatusNonSerialItemRequest.EventEnum.ITEM_RETURNED_TO_CENTRAL_STOCK);
        }

        log.info("Updating status for non serial item {} to {}", itemNumber, newStatus);
        stockServiceFacade.updateNonSerialStatus(new UpdateStatusNonSerialItemRequest()
            .storeId(storeId)
            .itemNumber(itemNumber)
            .fromStatus(UpdateStatusNonSerialItemRequest.FromStatusEnum.PENDING_SHIPMENT)
            .itemCount(quantity.intValue())
            .eventKey(UpdateStatusNonSerialItemRequest.EventKeyEnum.SHIPMENT_ID)
            .eventValue(shipment.getTrackingNumber())
            .toStatus(newStatus)
            .location(UpdateStatusNonSerialItemRequest.LocationEnum.IN_TRANSIT)
            .event(event)
        );
    }

    private void addSerializedItemToStoreTransfer(@NotNull final CreateShipmentItem item,
                                                  @NotNull final Shipment shipment,
                                                  @NotNull final CreateShipment createShipment,
                                                  @NotNull final Optional<ShipmentAddress> recipientLocation) throws InternalErrorException {

        final var transferItem = StoreTransferItem.builder()
            .shipment(shipment)
            .itemNumber(item.getItemNumber())
            .quantity(1)
            .build();

        transferItem.setSerialNumbers(List.of(item.getSerialNumber()));

        storeTransferItemRepository.save(transferItem);

        final var itemDetails = stockServiceFacade.getItemDetailsByItemNumber(item.getItemNumber())
            .orElseThrow(() -> new InternalErrorException("Item details not found for item number: " + item.getItemNumber()));

        UpdateSerialItemRequest.StatusEnum newStatus;
        UpdateSerialItemRequest.EventEnum event;
        if (createShipment.getRecipientStoreId() != null) {
            newStatus = UpdateSerialItemRequest.StatusEnum.SENT_TO_OTHER_STORE;
            event = UpdateSerialItemRequest.EventEnum.ITEM_SENT_TO_STORE;
        } else {
            event = recipientLocation.map(shipmentAddress -> UpdateSerialItemRequest.EventEnum.fromValue(shipmentAddress.getEvent().getValue()))
                .orElse(UpdateSerialItemRequest.EventEnum.ITEM_RETURNED_TO_CENTRAL_STOCK);

            newStatus = event == UpdateSerialItemRequest.EventEnum.ITEM_SENT_TO_TERMINAL_GRAVEYARD ?
                UpdateSerialItemRequest.StatusEnum.DISCARDED : UpdateSerialItemRequest.StatusEnum.RETURNED_TO_CENTRAL_STOCK;
        }

        log.info("Updating serial status for item {} / {}", item.getItemNumber(), item.getSerialNumber());
        stockServiceFacade.updateSerialStatus(new UpdateSerialItemRequest()
            .eventKey(UpdateSerialItemRequest.EventKeyEnum.SHIPMENT_ID)
            .eventValue(shipment.getTrackingNumber())
            .status(newStatus)
            .location(UpdateSerialItemRequest.LocationEnum.IN_TRANSIT)
            .event(event)
            .item(new Item()
                .itemNumber(item.getItemNumber())
                .addSerialDetailItem(new SerialDetail()
                    .type(SerialDetail.TypeEnum.valueOf(itemDetails.getItemSerialType().name()))
                    .value(item.getSerialNumber()))));
    }

    private StoreDetails validateIfCreateShipmentIsReady(CreateShipmentDetails shipmentDetails) throws InputErrorException {
        if (shipmentDetails.getRecipientName() == null) {
            throw new InputErrorException("Recipient must be set");
        }

        if (shipmentDetails.getType() == CreateShipmentType.SPECIFIC_ITEMS && shipmentDetails.getItemsAdded() == 0) {
            throw new InputErrorException("No items added to shipment");
        }

        if (shipmentDetails.getCourier() == null) {
            throw new InputErrorException("Courier must be set");
        }

        if (shipmentDetails.getTrackingNumber() != null) {
            throw new InputErrorException("Shipment has already been created");
        }

        return storeServiceFacade.getStore(shipmentDetails.getStoreId())
            .orElseThrow(() -> new InputErrorException("Sender store not found"));
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }

    private String generateRandomTrackingNumber() {
        StringBuilder trackingNumber = new StringBuilder();

        for (int i = 0; i < 18; i++) {
            trackingNumber.append(random.nextInt(10));
        }

        return trackingNumber.toString();
    }

    public ResponseEntity<byte[]> getShipmentLabel(@Nonnull final Integer storeId, String trackingNumber) {

        final var createShipment = createShipmentRepository.findByTrackingNumber(trackingNumber);

        if (createShipment.isEmpty() ||
            !createShipment.get().getStoreId().equals(storeId) ||
            createShipment.get().getTrackingLabel() == null) {

            return ResponseEntity.notFound().build();
        }

        byte[] bytes = Base64.getDecoder().decode(createShipment.get().getTrackingLabel());
        try (PDDocument srcDoc = PDDocument.load(new ByteArrayInputStream(bytes))) {

            PDFRenderer renderer = new PDFRenderer(srcDoc);

            try (PDDocument outDoc = new PDDocument()) {

                PDRectangle largePageSize =
                    new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());


                for (int i = 0; i < srcDoc.getNumberOfPages(); i++) {

                    BufferedImage bim = renderer.renderImageWithDPI(i, 300);

                    int minX = bim.getWidth(), minY = bim.getHeight();
                    int maxX = 0, maxY = 0;
                    int white = 0xFFFFFF;
                    for (int y = 0; y < bim.getHeight(); y++) {
                        for (int x = 0; x < bim.getWidth(); x++) {
                            int rgb = bim.getRGB(x, y) & 0xFFFFFF;
                            if (rgb != white) {
                                if (x < minX) minX = x;
                                if (x > maxX) maxX = x;
                                if (y < minY) minY = y;
                                if (y > maxY) maxY = y;
                            }
                        }
                    }

                    int pad = 5;
                    minX = Math.max(0, minX - pad);
                    minY = Math.max(0, minY - pad);
                    maxX = Math.min(bim.getWidth() - 1, maxX + pad);
                    maxY = Math.min(bim.getHeight() - 1, maxY + pad);

                    int cropW = Math.max(1, maxX - minX + 1);
                    int cropH = Math.max(1, maxY - minY + 1);
                    BufferedImage cropped = bim.getSubimage(minX, minY, cropW, cropH);

                    PDPage newPage = new PDPage(largePageSize);
                    outDoc.addPage(newPage);
                    var pdImage = LosslessFactory.createFromImage(outDoc, cropped);

                    try (PDPageContentStream cs = new PDPageContentStream(outDoc, newPage)) {

                        float halfWidth = largePageSize.getWidth() / 2f;

                        float topPadding = 50;
                        float bottomPadding = 50;
                        float maxWidth = halfWidth - 20;
                        float maxHeight = largePageSize.getHeight() - topPadding - bottomPadding;

                        float scale = Math.min(maxWidth / cropW, maxHeight / cropH);
                        float drawWidth = cropW * scale;
                        float drawHeight = cropH * scale;

                        float x = (halfWidth - drawWidth) / 2f;
                        float y = (largePageSize.getHeight() - drawHeight) / 2f;

                        cs.drawImage(pdImage, x, y, drawWidth, drawHeight);
                    }
                }

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                outDoc.save(baos);

                return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header("Content-Disposition", "attachment; filename=" + trackingNumber + ".pdf")
                    .body(baos.toByteArray());
            }

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.internalServerError().build();
        }
    }

    public CreateShipmentDetails getShipmentByTrackingNumber(String trackingNumber) {
        final var shipment = shipmentRepository.findShipmentByTrackingNumber(trackingNumber);

        if (shipment == null) {
            return null;
        }

        return CreateShipmentDetails.builder()
            .shipmentId(shipment.getId())
            .storeId(shipment.getStoreId())
            .pickupTime(shipment.getPickupTime())
            .trackingNumber(shipment.getTrackingNumber())
            .courier(shipment.getCourier())
            .handledBy(shipment.getHandledBy())
            .build();
    }

}
