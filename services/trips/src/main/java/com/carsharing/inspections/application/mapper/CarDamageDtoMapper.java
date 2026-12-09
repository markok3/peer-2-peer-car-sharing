package com.carsharing.inspections.application.mapper;

import com.carsharing.inspections.application.dto.CarDamageResponse;
import com.carsharing.inspections.application.dto.DamagePhotoResponse;
import com.carsharing.inspections.domain.model.CarDamage;
import com.carsharing.inspections.domain.model.CarDamageId;
import com.carsharing.inspections.domain.model.DamagePhoto;
import com.carsharing.inspections.domain.model.HostId;
import com.carsharing.inspections.domain.model.ListingId;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface CarDamageDtoMapper {

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "listingId", source = "listingId.value")
    CarDamageResponse toResponse(CarDamage damage);

    List<CarDamageResponse> toResponses(List<CarDamage> damages);

    @Mapping(target = "processed", expression = "java(photo.processed())")
    @Mapping(target = "thumbnailUrl", source = "urls.thumbnailUrl")
    @Mapping(target = "mediumUrl", source = "urls.mediumUrl")
    @Mapping(target = "largeUrl", source = "urls.largeUrl")
    DamagePhotoResponse toResponse(DamagePhoto photo);

    default ListingId toListingId(UUID id) {
        return new ListingId(id);
    }

    default HostId toHostId(UUID id) {
        return new HostId(id);
    }

    default CarDamageId toDamageId(UUID id) {
        return new CarDamageId(id);
    }
}
