package dk.nuuday.smrbo.shipping.model.ordering;

import dk.nuuday.smrbo.shipping.model.basket.ItemQuantity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderCard {
    private String description;
    private String itemNumber;
    @Builder.Default
    private Integer inStock = 0;
    @Builder.Default
    private Integer enRoute = 0;
    @Builder.Default
    private Integer minimumStockLevel = 0;
    private Boolean manualReplenishmentAllowed;
    @Builder.Default
    private ItemQuantity basketQuantity = new ItemQuantity();
    private  Integer ordered ;
}
