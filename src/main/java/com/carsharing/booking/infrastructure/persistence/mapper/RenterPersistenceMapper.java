package com.carsharing.booking.infrastructure.persistence.mapper;

import com.carsharing.booking.domain.model.Renter;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.infrastructure.persistence.entity.RenterJpaEntity;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = SharedMappingConfig.class)
public interface RenterPersistenceMapper {

    RenterJpaEntity toEntity(Renter renter);

    @Mapping(target = "id", ignore = true)
    void updateEntity(Renter renter, @MappingTarget RenterJpaEntity entity);

    default Renter toDomain(RenterJpaEntity entity) {
        return Renter.rehydrate(new RenterId(entity.getId()), entity.getLicenseValidUntil(), entity.isActive());
    }

    default UUID toUuid(RenterId id) {
        return id.value();
    }
}
