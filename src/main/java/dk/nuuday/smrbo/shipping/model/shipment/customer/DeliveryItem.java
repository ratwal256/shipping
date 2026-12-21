package dk.nuuday.smrbo.shipping.model.shipment.customer;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryItem implements Serializable {
    @Schema(description = "The itemNumber to order", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    @Schema(description = "External systems reference, could be orderId or orderNumber", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    @Length(max = 36)
    @NotEmpty
    private String reference;
    @Schema(description = "Additional line text printed below the item description on the packing slip 4 lines of 60 characters", example = "Datadelings kort til 88888888")
    @Length(max = 240)
    private String additionalText;
}
