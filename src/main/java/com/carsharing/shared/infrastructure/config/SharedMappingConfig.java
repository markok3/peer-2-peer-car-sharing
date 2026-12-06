package com.carsharing.shared.infrastructure.config;

import com.carsharing.shared.infrastructure.persistence.BaseEntity;
import org.mapstruct.Mapping;
import org.mapstruct.MapperConfig;
import org.mapstruct.MappingInheritanceStrategy;
import org.mapstruct.ReportingPolicy;

/**
 * Configuration shared by every MapStruct mapper in every module.
 * <ul>
 *   <li>Mappers are Spring beans.</li>
 *   <li>An unmapped target property fails the build.</li>
 *   <li>Auditing, soft-delete and version columns of {@link BaseEntity} are never set by mappers;
 *       they are managed by Spring Data auditing and Hibernate.</li>
 * </ul>
 */
@MapperConfig(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        mappingInheritanceStrategy = MappingInheritanceStrategy.AUTO_INHERIT_FROM_CONFIG
)
public interface SharedMappingConfig {

    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    BaseEntity toBaseEntity(Object source);
}
