package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host closed their own account. Listing reacts by delisting the host's cars.
 */
@Externalized("carsharing.hosts.host-accounts::#{hostId()}")
public record HostClosed(UUID eventId, Instant occurredAt, UUID hostId) implements DomainEvent {

    public static HostClosed of(UUID hostId) {
        return new HostClosed(UUID.randomUUID(), Instant.now(), hostId);
    }
}
