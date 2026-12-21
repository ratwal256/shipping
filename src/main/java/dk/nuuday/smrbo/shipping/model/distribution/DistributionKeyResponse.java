package dk.nuuday.smrbo.shipping.model.distribution;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributionKeyResponse implements Serializable {
    @Schema(description = "Id of the distribution key", example = "101", requiredMode = REQUIRED)
    private Long id;
    @Schema(description = "Distribution key type.", example = "WEEK", requiredMode = REQUIRED)
    private DistributionKeyType type;
    @Schema(description = "Name of distribution key.", example = "iPhone Pro fordeling", requiredMode = REQUIRED)
    private String name;
    @Schema(description = "Created at", example = "2023-04-02 23:22:11", requiredMode = REQUIRED)
    private LocalDateTime createdAt;
    @Schema(description = "Created by", example = "johndoe@nuuday.dk", requiredMode = REQUIRED)
    private String createdBy;
    @Schema(description = "Updated at", example = "2023-04-02 23:22:11", requiredMode = REQUIRED)
    private LocalDateTime updatedAt;
    @Schema(description = "Updated by", example = "johndoe@nuuday.dk", requiredMode = REQUIRED)
    private String updatedBy;
    @Schema(description = "A note", example = "Data collected from Power BI.", requiredMode = NOT_REQUIRED)
    private String note;
    @Schema(description = "Distribution key values", requiredMode = REQUIRED)
    private List<DistributionKeyValue> distributionKeyValues;
}
