package dk.nuuday.smrbo.shipping.model.shipment.create;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NonSpecificItem implements Serializable {
    private String itemType;
    private String description;
}
