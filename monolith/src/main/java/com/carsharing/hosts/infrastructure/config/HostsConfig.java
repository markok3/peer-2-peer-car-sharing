package com.carsharing.hosts.infrastructure.config;

import com.carsharing.hosts.application.config.PhoneVerificationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registers the Hosts module's configuration properties. */
@Configuration
@EnableConfigurationProperties(PhoneVerificationProperties.class)
public class HostsConfig {
}
