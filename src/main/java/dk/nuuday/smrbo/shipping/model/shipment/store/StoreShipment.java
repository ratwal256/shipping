package dk.nuuday.smrbo.shipping.model.shipment.store;

import dk.nuuday.smrbo.shipping.entities.CreateShipmentNonSpecificItem;
import dk.nuuday.smrbo.shipping.entities.ShipmentAddress;
import dk.nuuday.smrbo.shipping.model.ShipmentType;
import dk.nuuday.smrbo.shipping.model.shipment.create.Courier;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoreShipment implements Serializable {
    @Schema(description = "A unique id for this shipment", requiredMode = REQUIRED)
    private Long storeShipmentId;

    @Schema(description = "The type of shipment", example = "FROM_WAREHOUSE", requiredMode = REQUIRED)
    private ShipmentType type;

    @Schema(description = "The tracking number from the courier", requiredMode = REQUIRED)
    private String trackingNumber;

    @Schema(description = "Name of the sender", example = "Logistics Center", requiredMode = REQUIRED)
    private String sender;

    @Schema(description = "Name of the recipient", example = "YouSee Lyngby", requiredMode = REQUIRED)
    private String recipient;

    @Schema(description = "Will be set to 1 if shipment is from the warehouse")
    private Integer senderWarehouseId;

    @Schema(description = "Will be set to a store id if shipment is from another store")
    private Integer senderStoreId;

    @Schema(description = "Will be set to the store id of the receiver store", requiredMode = REQUIRED)
    private Integer storeId;

    @Schema(description = "The address of the receiver if it is a shipment address", requiredMode = NOT_REQUIRED)
    private ShipmentAddress shipmentAddress;

    @Schema(description = "Date and time when the shipment was created in the system", requiredMode = REQUIRED)
    private LocalDateTime createdDate;

    @Schema(description = "The expected delivery date when known")
    private LocalDate expectedDeliveryDate;

    @Schema(description = "The status of the shipment", example = "DELIVERED", requiredMode = REQUIRED)
    private StoreShipmentStatus status;

    @Schema(description = "The user who received the shipment", example = "johnjames@nuuday.dk", requiredMode = REQUIRED)
    private String handledBy;

    @Schema(description = "The date and time for shipment pickup", requiredMode = NOT_REQUIRED)
    private LocalDateTime pickupTime;

    @Schema(description = "The courier used for the shipment", example = "POSTNORD", requiredMode = REQUIRED)
    private Courier courier;

    @Schema(description = "The total number of expected items", requiredMode = REQUIRED)
    public Integer getTotalExpectedItems() {
        return items.stream()
                   .mapToInt(StoreShipmentItem::getExpectedQuantity)
                   .sum() +
               (nonSpecificItems != null ? nonSpecificItems
                   .stream()
                   .mapToInt(CreateShipmentNonSpecificItem::getQuantity)
                   .sum() : 0);
    }

    @Schema(description = "The total number of expected items", requiredMode = REQUIRED)
    public Integer getTotalReceivedItems() {
        return items.stream()
            .mapToInt(StoreShipmentItem::getReceivedQuantity)
            .sum();
    }

    @Schema(description = "The items in this shipment", requiredMode = REQUIRED)
    @Builder.Default
    private List<StoreShipmentItem> items = new ArrayList<>();

    @Schema(description = "Non specific items in the shipment", requiredMode = REQUIRED)
    private List<CreateShipmentNonSpecificItem> nonSpecificItems;
}
