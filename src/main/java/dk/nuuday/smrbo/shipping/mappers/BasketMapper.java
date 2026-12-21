package dk.nuuday.smrbo.shipping.mappers;

import dk.nuuday.smrbo.shipping.entities.Basket;
import dk.nuuday.smrbo.shipping.model.basket.BasketOverview;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface BasketMapper {
    @Mapping(target = "items", ignore = true)
    BasketOverview toBasketOverview(Basket basket);
}
