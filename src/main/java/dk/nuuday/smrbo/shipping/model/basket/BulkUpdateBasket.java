package dk.nuuday.smrbo.shipping.model.basket;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.Map;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
public class BulkUpdateBasket implements Serializable {
    @Schema(description = "Map of itemNumbers and quantity to add to basket", example = "{\"600631\": 1}", requiredMode = REQUIRED)
    private Map<String, Integer> items;
}
