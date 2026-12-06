package com.carsharing.shared.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PersistenceConfig {

    /**
     * Single source of "now" for the application, so dates are consistent and easy to control.
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
