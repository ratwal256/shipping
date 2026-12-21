package dk.nuuday.smrbo.shipping.model.shipment.store;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor(force = true)
public class StoreShipmentsResponse {

    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana")
    private String trackingId;

    @NonNull
    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @NonNull
    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @Schema(description = "List of shipments")
    private List<StoreShipment> shipments;

    @Schema(description = "Total count of shipments for requested search criteria", example = "1", requiredMode = REQUIRED)
    private Long totalShipmentsCount;
}
