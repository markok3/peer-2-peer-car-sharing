package com.carsharing.shared.infrastructure.config;

import org.mapstruct.MapperConfig;
import org.mapstruct.ReportingPolicy;

/**
 * Configuration shared by every MapStruct mapper in every module.
 * <ul>
 *   <li>Mappers are Spring beans.</li>
 *   <li>An unmapped target property fails the build.</li>
 *   <li>Mappers only translate between request/response records and domain values or aggregates. They never
 *       create or change aggregates: aggregates are built through their factory and business methods.</li>
 * </ul>
 */
@MapperConfig(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR
)
public interface SharedMappingConfig {
}
