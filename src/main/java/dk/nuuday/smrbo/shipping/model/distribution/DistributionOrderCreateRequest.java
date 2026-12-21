package dk.nuuday.smrbo.shipping.model.distribution;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
@NoArgsConstructor
@AllArgsConstructor
public class DistributionOrderCreateRequest implements Serializable {
    @Schema(description = "Item number", requiredMode = REQUIRED, example = "601132")
    @NotEmpty
    private String itemNumber;
    @Schema(description = "Number of this item to distribute", requiredMode = REQUIRED, example = "400")
    @NotNull
    @Min(1)
    private Integer quantity;
    @Schema(description = "Distribution key id", requiredMode = REQUIRED, example = "1")
    @NotNull
    private Long distributionKeyId;
    @Schema(description = "Set to true to deduct sellable stock on order date", requiredMode = REQUIRED, example = "false")
    private boolean deductSellableStock;
    @Schema(description = "The requested delivery date", requiredMode = NOT_REQUIRED, example = "2021-01-01")
    private LocalDate requestedDeliveryDate;
    @Schema(description = "When to place the order", requiredMode = NOT_REQUIRED, example = "2021-01-01")
    private LocalDate orderDate;

    @AssertTrue(message = "requestedDeliveryDate and orderDate cannot be in same request, but one is required")
    @Valid
    @JsonIgnore
    public boolean isRequestedDeliveryDateOrOrderDate() {
        return (requestedDeliveryDate == null) != (orderDate == null);
    }
}
