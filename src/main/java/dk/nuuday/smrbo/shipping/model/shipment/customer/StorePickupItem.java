package dk.nuuday.smrbo.shipping.model.shipment.customer;

import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;

import java.io.Serializable;
import java.time.LocalDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StorePickupItem implements Serializable {
    @Schema(description = "The itemNumber to order", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    @Schema(description = "External systems reference, could be orderId or orderNumber", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    @Length(max = 36)
    @NotEmpty
    private String reference;
    @Schema(description = "The ordered quantity", example = "1", requiredMode = REQUIRED)
    private Integer quantity;
    @Schema(description = "Shipment Status", requiredMode = REQUIRED, example = "CREATED")
    private ShipmentItemStatus status;
    @Schema(description = "The serial number of the prepared item", example = "1234567890")
    private SerialDetails serialDetails;
    @Schema(description = "Created timestamp", example = "2020-01-01 13:34:54", requiredMode = REQUIRED)
    private LocalDateTime createdAt;
    @Schema(description = "Updated timestamp", example = "2020-01-02 13:43:24")
    private LocalDateTime updatedAt;
}
