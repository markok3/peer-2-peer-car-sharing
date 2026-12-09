package com.carsharing.booking.infrastructure.config;

import com.carsharing.booking.application.config.BookingProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(BookingProperties.class)
public class BookingConfig {
}
