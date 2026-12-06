package com.carsharing.accounts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * A host account was created: this host may list cars.
 */
public record HostRegistered(UUID eventId, Instant occurredAt, UUID hostId, String email) implements DomainEvent {

    public static HostRegistered of(UUID hostId, String email) {
        return new HostRegistered(UUID.randomUUID(), Instant.now(), hostId, email);
    }
}
