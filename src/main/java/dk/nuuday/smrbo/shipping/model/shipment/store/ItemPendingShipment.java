package dk.nuuday.smrbo.shipping.model.shipment.store;

import dk.nuuday.smrbo.model.stock.ReturnItemsRequest;
import dk.nuuday.smrbo.model.stock.SerialDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemPendingShipment implements Serializable {
    @Schema(description = "The itemNumber", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    @Schema(description = "Short description/name of the item", example = "iPhone 11, 128gb, blue", requiredMode = REQUIRED)
    private String description;
    @Schema(description = "The items EAN number (barcode)", requiredMode = REQUIRED)
    private String ean;
    @Schema(description = "Image URL for the item")
    private String imageUrl;
    @Schema(description = "Serial or IMEI number for the item if any")
    private SerialDetail serialDetails;
    @Schema(description = "The reason for returning the item")
    private ReturnItemsRequest.ReturnReasonEnum returnReason;
    @Schema(description = "Comment about the return")
    private String returnComment;
    @Schema(description = "The stock item id for this item", requiredMode = REQUIRED, example = "13424")
    private Long stockItemId;
}
