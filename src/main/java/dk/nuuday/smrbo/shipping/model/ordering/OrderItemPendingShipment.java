package dk.nuuday.smrbo.shipping.model.ordering;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderItemPendingShipment implements Serializable {
    @Schema(description = "The IRIS item number", example = "600631", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "The IRIS item description", example = "iPhone 21 Pro Max", requiredMode = REQUIRED)
    private String description;
    @Schema(description = "Number of items ordered", requiredMode = REQUIRED)
    private Integer quantity;
    @Schema(description = "Number of items shipped so far", requiredMode = REQUIRED, example = "0")
    private Integer itemsShipped;
    @Schema(description = "Number of items missing", requiredMode = REQUIRED, example = "0")
    private Integer itemsMissing;
    @Schema(description = "The IRIS requisition number", requiredMode = NOT_REQUIRED, example = "123456789")
    private Integer requisitionNumber;
    @Schema(description = "The expected delivery date", requiredMode = NOT_REQUIRED, example = "2021-01-01")
    private LocalDate expectedDeliveryDate;
}
