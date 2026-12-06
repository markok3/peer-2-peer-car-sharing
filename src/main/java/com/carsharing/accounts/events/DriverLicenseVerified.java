package com.carsharing.accounts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DriverLicenseVerified(UUID eventId, Instant occurredAt, UUID renterId, LocalDate licenseExpiresOn)
        implements DomainEvent {

    public static DriverLicenseVerified of(UUID renterId, LocalDate licenseExpiresOn) {
        return new DriverLicenseVerified(UUID.randomUUID(), Instant.now(), renterId, licenseExpiresOn);
    }
}
