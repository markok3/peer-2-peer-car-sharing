package com.carsharing.accounts.infrastructure.persistence.mapper;

import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.HostAccount;
import com.carsharing.accounts.domain.model.HostId;
import com.carsharing.accounts.domain.model.PersonName;
import com.carsharing.accounts.infrastructure.persistence.entity.HostAccountJpaEntity;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = SharedMappingConfig.class)
public interface HostAccountPersistenceMapper {

    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    HostAccountJpaEntity toEntity(HostAccount account);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    void updateEntity(HostAccount account, @MappingTarget HostAccountJpaEntity entity);

    PersonName toPersonName(HostAccountJpaEntity entity);

    /**
     * Rebuilds the aggregate through its factory method so its invariants hold.
     */
    default HostAccount toDomain(HostAccountJpaEntity entity) {
        return HostAccount.rehydrate(new HostId(entity.getId()), toPersonName(entity), new Email(entity.getEmail()),
                entity.getStatus());
    }

    default UUID toUuid(HostId id) {
        return id.value();
    }
}
