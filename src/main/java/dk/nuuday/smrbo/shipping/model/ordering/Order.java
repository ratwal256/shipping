package dk.nuuday.smrbo.shipping.model.ordering;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Order implements Serializable {
    @Schema(description = "The internal order id", example = "5d44c7b9-9e78-4ef5-a376-25ffc70d78e3", requiredMode = REQUIRED)
    private String orderId;
    @Schema(description = "The store id", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "Name of the store", example = "YouSee Lyngby", requiredMode = REQUIRED)
    private String storeName;
    @Schema(description = "The order date", example = "2023-04-02", requiredMode = REQUIRED)
    private LocalDate orderDate;
    @Schema(description = "The IRIS requisition number", example = "32432421")
    private Integer requisitionNumber;
    @Schema(description = "Total number of items in the order", example = "10", requiredMode = REQUIRED)
    private int itemCount;
    @Schema(description = "The total number of items that has been shipped", example = "5", requiredMode = REQUIRED)
    private int itemsShipped;
    @Schema(description = "Status of the order", example = "CREATED", requiredMode = REQUIRED)
    private OrderStatus status;
    @Schema(description = "The items in the order", requiredMode = REQUIRED)
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();
}
