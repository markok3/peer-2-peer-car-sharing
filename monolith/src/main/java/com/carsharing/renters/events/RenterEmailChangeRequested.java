package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter asked to change their email. The new address gets a confirmation link with the token, the current one a
 * notice. The token is the only proof of owning the new address: it is in this event only so Notifications can send
 * it, and stays in the event publication registry until the email went out.
 *
 * @param newEmail  where the confirmation link goes
 * @param token     the raw confirmation token (the account keeps only its hash)
 * @param oldEmail  the current address, which gets a notice
 * @param expiresAt when the link stops working
 */
@Externalized("carsharing.renters.email-change-requests::#{renterId()}")
public record RenterEmailChangeRequested(UUID eventId, Instant occurredAt, UUID renterId, String newEmail, String token,
                                      String oldEmail, Instant expiresAt) implements DomainEvent {

    public static RenterEmailChangeRequested of(UUID renterId, String newEmail, String token, String oldEmail,
                                             Instant expiresAt) {
        return new RenterEmailChangeRequested(UUID.randomUUID(), Instant.now(), renterId, newEmail, token, oldEmail,
                expiresAt);
    }
}
