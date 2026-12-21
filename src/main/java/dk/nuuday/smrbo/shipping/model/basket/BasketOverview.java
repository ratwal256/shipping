package dk.nuuday.smrbo.shipping.model.basket;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
public class BasketOverview implements Serializable {
    @Schema(description = "Unique id for the basket", requiredMode = REQUIRED, example = "1")
    private Long id;
    @Schema(description = "Current status for the basket", example = "OPEN")
    private BasketStatus status;
    @Schema(description = "The store id for this basket", example = "7858")
    private Integer storeId;
    @Schema(description = "Date and time for when the basket is planned to be converted to an order")
    private LocalDateTime orderTime;
    @Schema(description = "List of items in the basket")
    @Builder.Default
    private List<BasketOverviewItem> items = new ArrayList<>();
    @Schema(description = "Details about the user who created the basket", requiredMode = REQUIRED, example = "someone@yousee.dk")
    private String createdBy;
    @Schema(description = "Details about the user who updated the basket", example = "someoneelse@yousee.dk")
    private String updatedBy;
    @Schema(description = "Number of items in the basket", example = "2")
    public Integer getTotalItemCount() {
        return items.stream().mapToInt(item -> item.getQuantity().getTotal()).sum();
    }
}
