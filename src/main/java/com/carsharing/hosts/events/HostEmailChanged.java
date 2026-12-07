package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The host confirmed their new email: it is now the login and the address of the account. The old address gets a
 * notice.
 */
public record HostEmailChanged(UUID eventId, Instant occurredAt, UUID hostId, String oldEmail, String newEmail)
        implements DomainEvent {

    public static HostEmailChanged of(UUID hostId, String oldEmail, String newEmail) {
        return new HostEmailChanged(UUID.randomUUID(), Instant.now(), hostId, oldEmail, newEmail);
    }
}
