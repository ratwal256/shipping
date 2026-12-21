package dk.nuuday.smrbo.shipping.model.shipment.customer;

import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerShipmentItemUpdate implements Serializable {
    @Schema(description = "External systems reference, could be orderId or orderNumber", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    private String reference;
    @Schema(description = "The itemNumber to order", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    @Schema(description = "Description of the item", requiredMode = REQUIRED, example = "Apple iPhone 12")
    private String description;
    @Schema(description = "The ordered quantity", example = "1")
    private Integer orderedQuantity;
    @Schema(description = "The shipped quantity", example = "1")
    private Integer shippedQuantity;
    @Schema(description = "The expected delivery date")
    private LocalDate expectedDeliveryDate;
    @Schema(description = "The courier tracking number")
    private String trackingNumber;
    @Schema(description = "The items current shipment status")
    private ShipmentItemStatus shipmentStatus;
    @Schema(description = "Error message in case the shipment was rejected")
    private String errorMessage;
    @Schema(description = "Serial details like IMEI, iccid etc")
    private List<SerialDetails> serialDetail;
}
