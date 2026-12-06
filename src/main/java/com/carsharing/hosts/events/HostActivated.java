package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The host finished onboarding (payout account and contractor agreement): from now on it may list cars.
 */
public record HostActivated(UUID eventId, Instant occurredAt, UUID hostId) implements DomainEvent {

    public static HostActivated of(UUID hostId) {
        return new HostActivated(UUID.randomUUID(), Instant.now(), hostId);
    }
}
