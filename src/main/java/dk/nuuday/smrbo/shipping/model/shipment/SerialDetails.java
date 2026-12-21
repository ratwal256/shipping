package dk.nuuday.smrbo.shipping.model.shipment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SerialDetails implements Serializable {
    @Schema(description = "The serial type", requiredMode = REQUIRED, example = "IMEI")
    private SerialDetailsType type;
    @Schema(description = "The serial value", requiredMode = REQUIRED, example = "357590497672740")
    private String value;
}
