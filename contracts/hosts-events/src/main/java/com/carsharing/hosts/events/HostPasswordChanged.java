package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host changed their password in the app (the other sessions were signed out). The account gets a notice.
 */
@Externalized("carsharing.hosts.host-accounts::#{hostId()}")
public record HostPasswordChanged(UUID eventId, Instant occurredAt, UUID hostId) implements DomainEvent {

    public static HostPasswordChanged of(UUID hostId) {
        return new HostPasswordChanged(UUID.randomUUID(), Instant.now(), hostId);
    }
}
