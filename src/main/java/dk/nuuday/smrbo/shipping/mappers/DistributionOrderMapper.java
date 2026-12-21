package dk.nuuday.smrbo.shipping.mappers;

import dk.nuuday.smrbo.model.stock.MinimumStockLevel;
import dk.nuuday.smrbo.model.stock.StoreItem;
import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.shipping.entities.DistributionKeyValue;
import dk.nuuday.smrbo.shipping.entities.DistributionOrder;
import dk.nuuday.smrbo.shipping.entities.DistributionOrderValue;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderDetails;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderStoreValue;
import dk.nuuday.smrbo.shipping.model.shipment.store.ItemEnRoute;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Mapper(componentModel = "spring")
public interface DistributionOrderMapper {

    @Mapping(target = "storeValues", expression = "java(getStoreValues(order, stores, minimumStockLevels, itemsEnRoute, sellableItems, mapValues))")
    @Mapping(target = "distributionKeyId", source = "order.distributionKey.id")
    @Mapping(target = "id", source = "order.id")
    @Mapping(target = "createdAt", source = "order.createdAt")
    @Mapping(target = "createdBy", source = "order.createdBy")
    @Mapping(target = "updatedAt", source = "order.updatedAt")
    @Mapping(target = "updatedBy", source = "order.updatedBy")
    DistributionOrderDetails mapDistributionOrderDetails(DistributionOrder order, List<StoreDetails> stores, List<MinimumStockLevel> minimumStockLevels, List<ItemEnRoute> itemsEnRoute, List<StoreItem> sellableItems, boolean mapValues);

    default List<DistributionOrderStoreValue> getStoreValues(DistributionOrder order, List<StoreDetails> stores, List<MinimumStockLevel> minimumStockLevels, List<ItemEnRoute> itemsEnRoute, List<StoreItem> sellableItems, boolean mapValues) {
        if (!mapValues) {
            return Collections.emptyList();
        }

        List<DistributionOrderStoreValue> storeValues = new ArrayList<>();
        for (StoreDetails store : stores) {
            final var distributionKeyValueStream = order.getDistributionKey().getDistributionKeyValues().stream().filter(it -> it.getKey().equals(store.getAoId() + ""));
            final var distributionQuantity = order.getDistributionOrderValues().stream().filter(it -> it.getStoreId().equals(store.getAoId())).findFirst().map(DistributionOrderValue::getQuantity).orElse(0);

            final Integer minimumStockLevel = minimumStockLevels.stream()
                .filter(stockLevel -> stockLevel.getItemNumber().equals(order.getItemNumber()))
                .filter(stockLevel -> stockLevel.getStoreId().equals(store.getAoId()))
                .map(MinimumStockLevel::getMinimum)
                .findFirst().orElse(0);

            final var enRoute = itemsEnRoute.stream()
                .filter(it -> it.getStoreId().equals(store.getAoId()))
                .map(ItemEnRoute::getQuantity)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(0);

            final int inStock = (int) sellableItems.stream()
                .filter(it -> it.getStoreId().equals(store.getAoId()))
                .count();

            DistributionOrderStoreValue storeValue = DistributionOrderStoreValue.builder()
                .storeId(store.getAoId())
                .storeName(store.getName())
                .distributionValue(distributionKeyValueStream.findFirst().map(DistributionKeyValue::getValue).orElse(BigDecimal.ZERO))
                .distributionQuantity(distributionQuantity)
                .minimumStockLevel(minimumStockLevel)
                .inStock(inStock)
                .enRoute(enRoute)
                .build();
            storeValues.add(storeValue);
        }

        return storeValues;
    }
}
