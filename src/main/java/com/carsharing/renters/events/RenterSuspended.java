package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * Staff suspended the renter account: it can no longer book.
 */
public record RenterSuspended(UUID eventId, Instant occurredAt, UUID renterId) implements DomainEvent {

    public static RenterSuspended of(UUID renterId) {
        return new RenterSuspended(UUID.randomUUID(), Instant.now(), renterId);
    }
}
