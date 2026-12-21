package dk.nuuday.smrbo.shipping.model.shipment.customer;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StorePickupShipment implements Serializable {

    @Schema(description = "Shipment reference", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    @Length(max = 36)
    @NotEmpty
    private String shipmentReference;

    @Schema(description = "The store id", requiredMode = REQUIRED, example = "7878")
    private Integer storeId;

    @Schema(description = "External systems reference, could be orderId or orderNumber", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    private String rootReference;

    @Schema(description = "The customers name", requiredMode = REQUIRED, example = "John Doe")
    private String customerName;

    @Schema(description = "The customers email address", requiredMode = REQUIRED, example = "john@doe.tld")
    private String customerEmail;

    @Schema(description = "The customers mobile number", requiredMode = REQUIRED, example = "22225031")
    private String customerMobileNumber;

    @Schema(description = "List of store pick up items", requiredMode = REQUIRED)
    private List<StorePickupItem> items;

    @Schema(description = "When the order was placed", example = "2020-01-01 12:03:02", requiredMode = REQUIRED)
    private LocalDateTime createdAt;

    @Schema(description = "When the order was last updated", example = "2020-01-02 13:04:23")
    private LocalDateTime updatedAt;

    @Schema(description = "When, if the order was cancelled", example = "2020-01-01 12:03:02")
    private LocalDateTime cancelledAt;

    @Schema(description = "Quote Number", example = "12345")
    private String quoteNumber;
}
