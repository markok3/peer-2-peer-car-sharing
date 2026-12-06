package com.carsharing.accounts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * A renter submitted a (new) driver's license. Until it is verified, the renter cannot book.
 */
public record DriverLicenseSubmitted(UUID eventId, Instant occurredAt, UUID renterId) implements DomainEvent {

    public static DriverLicenseSubmitted of(UUID renterId) {
        return new DriverLicenseSubmitted(UUID.randomUUID(), Instant.now(), renterId);
    }
}
