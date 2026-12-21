package dk.nuuday.smrbo.shipping.model.shipment.create;

import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateShipmentDetails implements Serializable {
    private StoreShipmentStatus status;
    private CreateShipmentType type;
    private String trackingNumber;
    private Integer storeId;
    private String recipientName;
    private Integer recipientStoreId;
    private Long recipientLocationId;
    private LocalDateTime pickupTime;
    private Integer weight;
    private Courier courier;
    private String handledBy;

    private Integer itemsPending;
    private Integer itemsAdded;

    private List<CreateShipmentItemDetails> items;

    private List<CreateShipmentNonSpecificItemDetails> nonSpecificItems;
    private Long shipmentId;
}
