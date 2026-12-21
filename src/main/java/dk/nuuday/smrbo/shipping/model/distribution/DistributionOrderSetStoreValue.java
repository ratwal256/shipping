package dk.nuuday.smrbo.shipping.model.distribution;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributionOrderSetStoreValue implements Serializable {
    @Schema(description = "The store id", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "Distribution quantity", requiredMode = REQUIRED)
    private Integer distributionQuantity;
}
