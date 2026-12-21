package dk.nuuday.smrbo.shipping.model.basket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class ItemQuantity implements Serializable {
    @Builder.Default
    private Integer manual = 0;
    @Builder.Default
    private Integer automatic = 0;
    @Builder.Default
    private Integer headQuarter = 0;

    public Integer getTotal() {
        return manual + automatic + headQuarter;
    }
}
