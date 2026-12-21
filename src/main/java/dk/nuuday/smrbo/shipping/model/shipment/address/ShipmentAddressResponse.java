package dk.nuuday.smrbo.shipping.model.shipment.address;

import dk.nuuday.smrbo.platform.rest.validation.Result;

import dk.nuuday.smrbo.shipping.entities.ShipmentAddress;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Response to create a Store")
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class ShipmentAddressResponse {

    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana")
    private String trackingId;

    @NonNull
    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @NonNull
    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @Schema(description = "The shipment store details")
    private List<ShipmentAddress> shipmentStores;

   }
