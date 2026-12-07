package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The renter confirmed their new email: it is now the login and the address of the account. The old address gets a
 * notice.
 */
public record RenterEmailChanged(UUID eventId, Instant occurredAt, UUID renterId, String oldEmail, String newEmail)
        implements DomainEvent {

    public static RenterEmailChanged of(UUID renterId, String oldEmail, String newEmail) {
        return new RenterEmailChanged(UUID.randomUUID(), Instant.now(), renterId, oldEmail, newEmail);
    }
}
