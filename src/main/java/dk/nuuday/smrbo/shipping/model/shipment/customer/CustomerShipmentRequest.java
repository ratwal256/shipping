package dk.nuuday.smrbo.shipping.model.shipment.customer;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.micrometer.common.util.StringUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerShipmentRequest implements Serializable {
    @Schema(description = "Which warehouse to ship items from.", example = "1")
    private Integer warehouseId;
    @Schema(description = "Which store to do click and collect from.", example = "1234")
    private Integer storeId;
    @Schema(description = "External systems reference, could be orderId or orderNumber", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    @Size(max = 36, message = "Can be up to 36 characters")
    @NotEmpty
    private String rootReference;
    @Schema(description = "External systems reference for the shipment", requiredMode = REQUIRED, example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86")
    @NotEmpty
    @Size(max = 100)
    private String shipmentTrackingId;
    @Schema(description = "URL where shipment updates should be sent to.", requiredMode = REQUIRED, example = "https://netcracker-dummy-dev.smrbo.np-nuuazure.dk/v1")
    private String callbackURL;
    @Schema(description = "The requested delivery method", requiredMode = REQUIRED, example = "HOME_DELIVERY")
    @NotNull
    private DeliveryMethod deliveryMethod;
    @Schema(description = "Details about the delivery type and method", requiredMode = REQUIRED)
    private @Valid DeliveryDetails deliveryDetails;
    @Schema(description = "Customer contact information", requiredMode = REQUIRED)
    private @Valid CustomerDetails customerDetails;
    @Schema(description = "List of items to send", requiredMode = REQUIRED)
    private List<DeliveryItem> deliveryItems;
    @Schema(description = "Quote number from Dawn", example = "4567")
    private String quoteNumber;
    @Schema(description = "Retry Flag to retry the Rejected Customer order ", requiredMode = NOT_REQUIRED)
    private Boolean retryFlag;


    @AssertTrue(message = "storeId and warehouseId cannot be in same request, but one is required")
    @Valid
    @JsonIgnore
    public boolean isValidRequest() {
        return (storeId == null) != (warehouseId == null);
    }

    @AssertTrue(message = "SPECIFIC_DROP_POINT requires deliveryDetails.dropPointId to be set")
    @Valid
    @JsonIgnore
    public boolean isDropPointId() {
        return deliveryMethod != DeliveryMethod.SPECIFIC_DROP_POINT ||
            (deliveryDetails != null && deliveryDetails.getDropPointId() != null && deliveryDetails.getDropPointId() != 0);
    }

    @AssertTrue(message = "For STORE_PICKUP storeId must be set and warehouseId must be null")
    @Valid
    @JsonIgnore
    public boolean isValidDeliveryMethodForStore() {
        if (deliveryMethod == DeliveryMethod.STORE_PICKUP) {
            return storeId != null && warehouseId == null;
        }

        var warehouseDeliveryMethods = List.of(DeliveryMethod.HOME_DELIVERY,
            DeliveryMethod.HOME_DELIVERY_FLEX,
            DeliveryMethod.SPECIFIC_DROP_POINT,
            DeliveryMethod.NEAREST_DROP_POINT);

        if (warehouseDeliveryMethods.contains(deliveryMethod)) {
            return warehouseId != null && storeId == null;
        }

        return true;
    }

    @AssertTrue(message = "HOME_DELIVERY_FLEX requires deliveryDetails.deliveryInstructions to be set")
    @Valid
    @JsonIgnore
    public boolean hasDeliveryInstructions() {
        return deliveryMethod != DeliveryMethod.HOME_DELIVERY_FLEX ||
            (deliveryDetails != null && StringUtils.isNotBlank(deliveryDetails.getDeliveryInstructions()));
    }

}
