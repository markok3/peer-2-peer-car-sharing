package com.carsharing.accounts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record RenterRegistered(UUID eventId, Instant occurredAt, UUID renterId, String email) implements DomainEvent {

    public static RenterRegistered of(UUID renterId, String email) {
        return new RenterRegistered(UUID.randomUUID(), Instant.now(), renterId, email);
    }
}
