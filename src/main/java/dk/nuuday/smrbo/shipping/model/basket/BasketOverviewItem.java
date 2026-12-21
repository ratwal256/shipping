package dk.nuuday.smrbo.shipping.model.basket;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
public class BasketOverviewItem implements Serializable {
    @Schema(description = "Iris item number that is being ordered", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    @Schema(description = "Number of this item to be ordered", requiredMode = REQUIRED)
    @Builder.Default
    private ItemQuantity quantity = new ItemQuantity();
    @Schema(description = "Details about the user who added the item to the basket", requiredMode = REQUIRED, example = "someone@yousee.dk")
    private String createdBy;
    @Schema(description = "Details about the user who updated the item in the basket", requiredMode = REQUIRED, example = "someoneelse@yousee.dk")
    private String updatedBy;
    @Schema(description = "Item description from IRIS")
    private String description;
    @Schema(description = "Item EAN number")
    private String ean;
    @Schema(description = "True if manual replenishment is allowed for this item")
    private boolean manualReplenishmentAllowed;
}
