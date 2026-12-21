package dk.nuuday.smrbo.shipping.model.ordering;

import dk.nuuday.smrbo.shipping.model.shipment.SerialDetails;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderItemShipment implements Serializable {
    @Schema(description = "The postal tracking code", example = "00373501093094477864", requiredMode = REQUIRED)
    private String trackingNumber;
    @Schema(description = "The status of the shipment", example = "CREATED", requiredMode = REQUIRED)
    private StoreShipmentStatus status;
    @Schema(description = "The number of this item in the shipment", example = "1", requiredMode = REQUIRED)
    private int quantity;
    @Schema(description = "The serial numbers of the items in the shipment")
    private List<SerialDetails> serialDetails;
}
