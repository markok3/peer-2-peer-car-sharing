package com.carsharing.hosts.infrastructure.config;

import com.carsharing.hosts.application.config.HostsProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registers the Hosts module's settings ({@code app.hosts.*}). */
@Configuration
@EnableConfigurationProperties(HostsProperties.class)
public class HostsConfig {
}
