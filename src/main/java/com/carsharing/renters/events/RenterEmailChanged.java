package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter confirmed their new email: it is now the login and the address of the account. The old address gets a
 * notice.
 */
@Externalized("carsharing.renters.renter-accounts::#{renterId()}")
public record RenterEmailChanged(UUID eventId, Instant occurredAt, UUID renterId, String oldEmail, String newEmail)
        implements DomainEvent {

    public static RenterEmailChanged of(UUID renterId, String oldEmail, String newEmail) {
        return new RenterEmailChanged(UUID.randomUUID(), Instant.now(), renterId, oldEmail, newEmail);
    }
}
