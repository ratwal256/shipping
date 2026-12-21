package dk.nuuday.smrbo.shipping.model.distribution;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DistributionKeyUpdateRequest implements Serializable {

    @Schema(description = "Name of distribution key.", example = "iPhone Pro fordeling", requiredMode = REQUIRED)
    private String name;
    @Schema(description = "Distribution key note..", example = "Data collected from Power BI.", requiredMode = NOT_REQUIRED)
    private String note;
    @Schema(description = "Distribution key values", requiredMode = NOT_REQUIRED)
    private List<DistributionKeyValue> distributionKeyValues;
}
