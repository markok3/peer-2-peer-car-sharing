package com.carsharing.listing.infrastructure.persistence.mapper;

import com.carsharing.listing.domain.model.Host;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.infrastructure.persistence.entity.HostJpaEntity;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = SharedMappingConfig.class)
public interface HostPersistenceMapper {

    HostJpaEntity toEntity(Host host);

    @Mapping(target = "id", ignore = true)
    void updateEntity(Host host, @MappingTarget HostJpaEntity entity);

    default Host toDomain(HostJpaEntity entity) {
        return Host.rehydrate(new HostId(entity.getId()), entity.isActive());
    }

    default UUID toUuid(HostId id) {
        return id.value();
    }
}
