package com.carsharing.accounts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record HostDeactivated(UUID eventId, Instant occurredAt, UUID hostId) implements DomainEvent {

    public static HostDeactivated of(UUID hostId) {
        return new HostDeactivated(UUID.randomUUID(), Instant.now(), hostId);
    }
}
