package dk.nuuday.smrbo.shipping.model.shipment.address;

import dk.nuuday.smrbo.model.stock.UpdateSerialItemRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.validation.annotation.Validated;

@Data
@Schema(description = "Request to create a Store")
@Builder
@Validated
@NoArgsConstructor
@AllArgsConstructor
public class UpdateShipmentAddressRequest {
    @Schema(description = "AO Id", example = "1")
    private Integer aoId;
    @Schema(description = "Name of Shipment store", example = "Logikstik centeret")
    private String name;
    @Schema(description = "Description", example = "Nuuday ")
    private String description;
    @Schema(description = "Street name and number", example = "Hovedgaden 1")
    private String address1;
    @Schema(description = "additional address information", example = "Butik 1")
    private String address2;
    @Schema(description = "City", example = "Copenhagen")
    private String city;
    @Schema(description = "Postal code", example = "2100")
    private String postal;
    @Schema(description = "Email", example = "bb@aa.com")
    @NotEmpty
    private String email;
    @Schema(description = "Phone number", example = "12345678")
    private String phone;
    @Schema(description = "The delivery note to use", example = "REPAIR")
    private DeliveryNote deliveryNote;
    @Schema(description = "The event to use for bookkeeping when sending items", example = "ITEM_SENT_TO_TERMINAL_GRAVEYARD")
    private UpdateSerialItemRequest.EventEnum event;
}
