package com.carsharing.payments.infrastructure.config;

import com.carsharing.payments.application.config.PaymentsProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PaymentsProperties.class)
public class PaymentsConfig {
}
