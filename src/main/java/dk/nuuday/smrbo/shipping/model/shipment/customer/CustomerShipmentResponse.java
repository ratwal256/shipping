package dk.nuuday.smrbo.shipping.model.shipment.customer;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor(force = true)
public class CustomerShipmentResponse implements Serializable {
    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana", requiredMode = REQUIRED)
    private String trackingId;

    @NonNull
    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @NonNull
    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @Schema(description = "External systems reference, could be orderId or orderNumber", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    private String rootReference;
    @Schema(description = "External systems reference for the shipment", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    @NotEmpty
    @Size(max = 100)
    private String shipmentTrackingId;
    @Schema(description = "List of items to send", requiredMode = REQUIRED)
    private List<DeliveryItemResponse> deliveryItems;
    @Schema(description = "Quote number from Dawn", example = "4567")
    private String quoteNumber;
}
