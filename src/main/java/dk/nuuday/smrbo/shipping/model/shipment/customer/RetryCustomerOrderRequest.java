package dk.nuuday.smrbo.shipping.model.shipment.customer;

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
@NoArgsConstructor
@AllArgsConstructor
public class RetryCustomerOrderRequest implements Serializable {


    @Schema(description = " List of shipment references to retry the order", requiredMode = REQUIRED)
    private List<String> shipmentReferences;
}
