package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * Staff suspended the host account. Listing reacts by delisting the host's cars.
 */
public record HostSuspended(UUID eventId, Instant occurredAt, UUID hostId) implements DomainEvent {

    public static HostSuspended of(UUID hostId) {
        return new HostSuspended(UUID.randomUUID(), Instant.now(), hostId);
    }
}
