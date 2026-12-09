package com.carsharing.shared.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on {@code @Scheduled} jobs (for example Booking's request expiry). Technical only; the jobs live in their
 * modules.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
