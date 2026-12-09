package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The whole contact of a renter as it is now (event-carried state transfer, migration step 0b,
 * docs/architecture/migration-step-0b-contact-copies-v1.md): published when the account is opened and after every change
 * of name, confirmed email or email preferences, and when it is closed. Other modules keep their own copy from it
 * instead of asking Renters; the latest {@code occurredAt} wins.
 * <p>
 * Its topic is compacted and keyed by the renter id, so Kafka keeps the latest snapshot of every renter for good and a
 * new service builds its copy by reading the topic from the start.
 *
 * @param tripUpdateEmails   the renter wants emails about bookings and trips
 * @param tipsAndOfferEmails the renter agreed to tips and offers by email
 * @param closed             the renter closed the account
 */
@Externalized("carsharing.renters.renter-contacts::#{renterId()}")
public record RenterContactDetailsChanged(UUID eventId, Instant occurredAt, UUID renterId, String email,
                                          String firstName, String lastName, boolean tripUpdateEmails,
                                          boolean tipsAndOfferEmails, boolean closed) implements DomainEvent {

    public static RenterContactDetailsChanged of(UUID renterId, String email, String firstName, String lastName,
                                                 boolean tripUpdateEmails, boolean tipsAndOfferEmails,
                                                 boolean closed) {
        return new RenterContactDetailsChanged(UUID.randomUUID(), Instant.now(), renterId, email, firstName, lastName,
                tripUpdateEmails, tipsAndOfferEmails, closed);
    }
}
