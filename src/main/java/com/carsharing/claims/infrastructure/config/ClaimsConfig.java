package com.carsharing.claims.infrastructure.config;

import com.carsharing.claims.application.config.ClaimProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ClaimProperties.class)
public class ClaimsConfig {
}
