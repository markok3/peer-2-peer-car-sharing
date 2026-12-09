package com.carsharing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.modulith.Modulithic;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * The Trips service (migration step 11, docs/architecture/migration-step-11-trips-service-v1.md): what is left of the
 * modular monolith once the other contexts became services. Booking, Payments, Trip inspections, Damage claims and
 * Balances stay together because they call each other on write paths (grouping v2); Spring Modulith still keeps their
 * boundaries.
 */
@Modulithic(sharedModules = "shared")
@EnableAsync
@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")
@SpringBootApplication
public class TripsApplication {

    public static void main(String[] args) {
        SpringApplication.run(TripsApplication.class, args);
    }
}
