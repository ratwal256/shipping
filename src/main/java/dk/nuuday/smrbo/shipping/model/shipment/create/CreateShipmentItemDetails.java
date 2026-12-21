package dk.nuuday.smrbo.shipping.model.shipment.create;

import dk.nuuday.smrbo.model.stock.ReturnItemsRequest;
import dk.nuuday.smrbo.model.stock.SerialDetail;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateShipmentItemDetails implements Serializable {
    private Long id;
    private String itemNumber;
    private String itemGroup;
    private String description;
    private SerialDetail serialDetails;
    private String ean;
    private ReturnItemsRequest.ReturnReasonEnum reason;
    private Long stockItemId;
}
