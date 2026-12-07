package com.carsharing.inspections.infrastructure.config;

import com.carsharing.inspections.application.config.InspectionProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(InspectionProperties.class)
public class InspectionsConfig {
}
