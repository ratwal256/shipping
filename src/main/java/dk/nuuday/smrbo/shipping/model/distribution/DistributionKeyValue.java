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
public class DistributionKeyValue implements Serializable {

    @Schema(description = "Distribution key type. For WEEK: MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY. For STORE: any valid store id.", example = "MONDAY", requiredMode = REQUIRED)
    private String key;

    @Schema(description = "Distribution key value.", example = "10", requiredMode = REQUIRED)
    private BigDecimal value;

}
