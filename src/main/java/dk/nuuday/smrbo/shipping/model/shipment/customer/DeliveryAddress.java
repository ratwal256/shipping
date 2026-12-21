package dk.nuuday.smrbo.shipping.model.shipment.customer;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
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
public class DeliveryAddress implements Serializable {
    @Schema(description = "The first address line", requiredMode = REQUIRED, example = "Teglholmsgade 1")
    @Size(max = 36)
    @NotEmpty
    private String addressLine1;
    @Schema(description = "The second address line", requiredMode = REQUIRED, example = "2450 København")
    @Size(max = 36)
    @NotEmpty
    private String addressLine2;
    @Schema(description = "The third address line")
    @Size(max = 36)
    private String addressLine3;
    @Schema(description = "The forth address line")
    @Size(max = 36)
    private String addressLine4;
    @Schema(description = "The fifth address line")
    @Size(max = 36)
    private String addressLine5;
}
