package com.carsharing.accounts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record RenterDeactivated(UUID eventId, Instant occurredAt, UUID renterId) implements DomainEvent {

    public static RenterDeactivated of(UUID renterId) {
        return new RenterDeactivated(UUID.randomUUID(), Instant.now(), renterId);
    }
}
