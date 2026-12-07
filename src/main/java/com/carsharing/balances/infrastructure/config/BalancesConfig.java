package com.carsharing.balances.infrastructure.config;

import com.carsharing.balances.application.config.BalancesProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(BalancesProperties.class)
public class BalancesConfig {
}
