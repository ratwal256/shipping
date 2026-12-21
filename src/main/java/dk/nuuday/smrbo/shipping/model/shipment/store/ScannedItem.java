package dk.nuuday.smrbo.shipping.model.shipment.store;

import dk.nuuday.smrbo.model.stock.SerialDetail;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetailsType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScannedItem implements Serializable {
    @Schema(description = "The itemNumber to order", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    @Schema(description = "The manufacturer name", requiredMode = REQUIRED, example = "Apple")
    private String manufacturer;
    @Schema(description = "Short description/name of the item", requiredMode = REQUIRED, example = "iPhone 11, 128gb, blue")
    private String description;
    @Schema(description = "The product type", requiredMode = REQUIRED, example = "Terminal")
    private String productType;
    @Schema(description = "The items EAN number (barcode)", requiredMode = REQUIRED)
    private String ean;
    @Schema(description = "The items serial detail type", requiredMode = REQUIRED, example = "IMEI")
    private SerialDetailsType serialDetailsType;
    @Schema(description = "Serial number or IMEI number details", requiredMode = REQUIRED)
    @Builder.Default
    private List<SerialDetail> serialDetails = new ArrayList<>();
    @Schema(description = "Amount of this item in the shipment", requiredMode = REQUIRED, example = "1")
    private Integer expectedQuantity;
    @Schema(description = "Amount of this item scanned so far", requiredMode = REQUIRED, example = "0")
    private Integer receivedQuantity;
}
