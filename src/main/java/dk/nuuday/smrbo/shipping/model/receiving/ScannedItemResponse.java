package dk.nuuday.smrbo.shipping.model.receiving;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.model.shipment.store.ScannedItem;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipment;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class ScannedItemResponse {
    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana")
    private String trackingId;

    @NonNull
    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @NonNull
    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @NonNull
    @Schema(description = "The action that the frontend needs to react on.", requiredMode = REQUIRED)
    private Action action;

    @NonNull
    @Schema(description = "Where should this item go", requiredMode = REQUIRED)
    private Destination sendTo;

    @Schema(description = "The scanned item found in the stock service. Will contain details about imei or serial number.")
    private ScannedItem item;

    @Schema(description = "The updated status of the entire shipment")
    private StoreShipment shipment;
}
