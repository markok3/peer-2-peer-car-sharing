package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The ID verification provider approved the renter's driver's license: the renter may book until it expires.
 */
public record DriverLicenseVerified(UUID eventId, Instant occurredAt, UUID renterId, LocalDate licenseExpiresOn) implements DomainEvent {

    public static DriverLicenseVerified of(UUID renterId, LocalDate licenseExpiresOn) {
        return new DriverLicenseVerified(UUID.randomUUID(), Instant.now(), renterId, licenseExpiresOn);
    }
}
