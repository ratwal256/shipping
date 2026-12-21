package dk.nuuday.smrbo.shipping.model.shipment.store;

import dk.nuuday.smrbo.shipping.model.receiving.Destination;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.SerialDetailsType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.lang.NonNull;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class StoreShipmentItem implements Serializable {
    @Schema(description = "Internal id of the store shipment item", requiredMode = REQUIRED, example = "1")
    private Long id;
    @Schema(description = "Reference to the IRIS order for this item", requiredMode = NOT_REQUIRED, example = "13234")
    private Integer irisOrderId;
    @Schema(description = "Reference to the internal order for this item", requiredMode = REQUIRED, example = "17d8b1d0-cea3-4d70-8472-f11131289504")
    private String storeOrderId;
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
    @Schema(description = "Amount of this item in the shipment", requiredMode = REQUIRED, example = "1")
    private Integer expectedQuantity;
    @Schema(description = "Amount of this item scanned so far", requiredMode = REQUIRED, example = "0")
    private Integer receivedQuantity;
    @Schema(description = "The sorting destination for the item")
    private Destination sendTo;
    @Schema(description = "The serial number / IMEI details expected in the shipment", requiredMode = REQUIRED)
    @Builder.Default
    private List<SerialDetails> expectedSerialDetails = new ArrayList<>();
    @Schema(description = "The serial number / IMEI details scanned so far", requiredMode = REQUIRED)
    @Builder.Default
    private List<SerialDetails> receivedSerialDetails = new ArrayList<>();
    @Schema(description = "Information about serial details type of item", requiredMode = REQUIRED, example = "IMEI")
    @NonNull
    private SerialDetailsType serialType;
}
