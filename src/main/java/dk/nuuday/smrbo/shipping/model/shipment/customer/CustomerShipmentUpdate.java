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
public class CustomerShipmentUpdate implements Serializable {
    @Schema(description = "Which warehouse items will be shipped from.", example = "1")
    private Integer warehouseId;
    @Schema(description = "Which storeId click and collect was made in", example = "1234")
    private Integer storeId;
    @Schema(description = "External systems reference, could be orderId or orderNumber", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    private String rootReference;
    @Schema(description = "External systems reference for the shipment", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    private String shipmentTrackingId;
    @Schema(description = "A list of items that has been updated", requiredMode = REQUIRED)
    private List<CustomerShipmentItemUpdate> items;
}

