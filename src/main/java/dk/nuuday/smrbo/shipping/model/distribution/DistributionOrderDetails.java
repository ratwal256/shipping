package dk.nuuday.smrbo.shipping.model.distribution;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributionOrderDetails implements Serializable {
    @Schema(description = "Id of the distribution order", requiredMode = REQUIRED)
    private Long id;
    @Schema(description = "Item number", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "Item description", requiredMode = REQUIRED)
    private String itemDescription;
    @Schema(description = "Item group id", requiredMode = REQUIRED)
    private String itemGroupId;
    @Schema(description = "Number of items to order", requiredMode = REQUIRED)
    private Integer quantity;
    @Schema(description = "Distribution key id", requiredMode = REQUIRED)
    private Long distributionKeyId;
    @Schema(description = "Status of the order", requiredMode = REQUIRED)
    private DistributionOrderStatus status;
    @Schema(description = "Requested delivery date", requiredMode = NOT_REQUIRED)
    private LocalDate requestedDeliveryDate;
    @Schema(description = "Order date", requiredMode = NOT_REQUIRED)
    private LocalDate orderDate;
    @Schema(description = "If true the order will deduct sellable stock", requiredMode = REQUIRED)
    private boolean deductSellableStock;
    @Schema(description = "Date and time of creation", requiredMode = REQUIRED)
    private LocalDateTime createdAt;
    @Schema(description = "User that created the order", requiredMode = REQUIRED)
    private String createdBy;
    @Schema(description = "Date and time of last update", requiredMode = REQUIRED)
    private LocalDateTime updatedAt;
    @Schema(description = "User that last updated the order", requiredMode = REQUIRED)
    private String updatedBy;
    @Schema(description = "List of store values", requiredMode = REQUIRED)
    private List<DistributionOrderStoreValue> storeValues;
}
