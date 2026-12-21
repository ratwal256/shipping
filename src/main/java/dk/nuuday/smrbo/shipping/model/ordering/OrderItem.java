package dk.nuuday.smrbo.shipping.model.ordering;

import dk.nuuday.smrbo.shipping.model.basket.ItemQuantity;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderItem implements Serializable {
    @Schema(description = "The IRIS item number", example = "600631", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "Description of the item", example = "iPhone 14", requiredMode = REQUIRED)
    private String description;
    @Schema(description = "Number of items ordered", requiredMode = REQUIRED)
    private ItemQuantity quantity;
    @Schema(description = "Details about the user who added the item to the basket", example = "someone@yousee.dk")
    private String createdBy;
    @Schema(description = "Number of items shipped so far", requiredMode = REQUIRED, example = "0")
    private int itemsShipped;
    @Schema(description = "The shipments of this order item", requiredMode = REQUIRED)
    private List<OrderItemShipment> shipments;
    @Schema(description = "The status of the order item", requiredMode = REQUIRED)
    private ShipmentItemStatus status;
    @Schema(description = "The error message if the order item is rejected", example = "Invalid item number", requiredMode = NOT_REQUIRED)
    private String error;
}
