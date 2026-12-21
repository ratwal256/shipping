package dk.nuuday.smrbo.shipping.mappers;

import dk.nuuday.smrbo.shipping.entities.DistributionKey;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface DistributionKeyResponseMapper {
     DistributionKeyResponse toDistributionKeyResponse(DistributionKey distributionKey);

}
