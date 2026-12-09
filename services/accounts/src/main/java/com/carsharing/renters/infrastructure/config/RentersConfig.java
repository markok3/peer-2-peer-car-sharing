package com.carsharing.renters.infrastructure.config;

import com.carsharing.renters.application.config.RentersProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RentersProperties.class)
public class RentersConfig {
}
