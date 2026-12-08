package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A host logged in for the first time and got a host account. It is still onboarding: it cannot list cars yet.
 */
@Externalized("carsharing.hosts.host-accounts::#{hostId()}")
public record HostRegistered(UUID eventId, Instant occurredAt, UUID hostId, String email) implements DomainEvent {

    public static HostRegistered of(UUID hostId, String email) {
        return new HostRegistered(UUID.randomUUID(), Instant.now(), hostId, email);
    }
}
