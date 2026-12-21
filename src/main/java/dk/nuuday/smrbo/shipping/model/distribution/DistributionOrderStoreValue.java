package dk.nuuday.smrbo.shipping.model.distribution;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributionOrderStoreValue implements Serializable {
    @Schema(description = "The store id", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The store name", requiredMode = REQUIRED)
    private String storeName;
    @Schema(description = "Distribution value in percent", requiredMode = REQUIRED)
    private BigDecimal distributionValue;
    @Schema(description = "Distribution quantity", requiredMode = REQUIRED)
    private Integer distributionQuantity;
    @Builder.Default
    @Schema(description = "The store's current stock", requiredMode = REQUIRED)
    private Integer inStock = 0;
    @Builder.Default
    @Schema(description = "The store's current en route", requiredMode = REQUIRED)
    private Integer enRoute = 0;
    @Builder.Default
    @Schema(description = "The store's current minimum stock level", requiredMode = REQUIRED)
    private Integer minimumStockLevel = 0;
}
