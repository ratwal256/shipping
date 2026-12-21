package dk.nuuday.smrbo.shipping.model.distribution;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DistributionOrderUpdateRequest implements Serializable {
    @Schema(description = "Item number to change to", requiredMode = NOT_REQUIRED, example = "601132")
    private String itemNumber;
    @Schema(description = "Number of this item to distribute", requiredMode = NOT_REQUIRED, example = "400")
    private Integer quantity;
    @Schema(description = "Distribution key id", requiredMode = NOT_REQUIRED, example = "1")
    private Long distributionKeyId;
    @Schema(description = "Set to true to deduct sellable stock on order date", requiredMode = NOT_REQUIRED, example = "false")
    private Boolean deductSellableStock;
    @Schema(description = "The requested delivery date", requiredMode = NOT_REQUIRED, example = "2021-01-01")
    private LocalDate requestedDeliveryDate;
    @Schema(description = "When to place the order", requiredMode = NOT_REQUIRED, example = "2021-01-01")
    private LocalDate orderDate;
    @Schema(description = "List of store values", requiredMode = NOT_REQUIRED)
    private List<DistributionOrderSetStoreValue> storeValues;

    @AssertTrue(message = "requestedDeliveryDate and orderDate cannot be in same request, but one is required")
    @Valid
    @JsonIgnore
    public boolean isRequestedDeliveryDateOrOrderDate() {
        return (requestedDeliveryDate == null) != (orderDate == null);
    }
}
