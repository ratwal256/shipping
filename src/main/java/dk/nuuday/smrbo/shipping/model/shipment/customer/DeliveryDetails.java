package dk.nuuday.smrbo.shipping.model.shipment.customer;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryDetails implements Serializable {
    @Schema(description = "Which courier to use for shipment. Will default to POSTNORD", example = "POSTNORD")
    private dk.nuuday.smrbo.model.iris.DeliveryDetails.CourierEnum courier;
    @Schema(description = "The address to ship to")
    private @Valid DeliveryAddress deliveryAddress;
    @Schema(description = "Special instructions to the courier", example = "Leave in bikeshed")
    @Size(max = 50)
    private String deliveryInstructions;
    @Schema(description = "In case of SPECIFIC_DROP_POINT delivery this field must contain the drop point id")
    private Integer dropPointId;
    @Schema(description = "Set to true if shipment has multiple items and they are allowed to be split up", example = "false")
    private boolean partialDeliveryAllowed;
    @Schema(description = "A requested delivery date in the format YYYY-MM-DD. If not set, the delivery will be as soon as possible", example = "2021-03-01", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private LocalDate requestedDeliveryDate;
}
