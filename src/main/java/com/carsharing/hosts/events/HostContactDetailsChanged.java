package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The whole contact of a host as it is now (event-carried state transfer, migration step 0b,
 * docs/architecture/migration-step-0b-contact-copies-v1.md): published when the account is opened and after every change
 * of name, confirmed email, email preferences, verified mobile number or text message preferences, and when it is
 * closed. Other modules keep their own copy from it instead of asking Hosts; the latest {@code occurredAt} wins.
 * <p>
 * Its topic is compacted and keyed by the host id, so Kafka keeps the latest snapshot of every host for good and a new
 * service builds its copy by reading the topic from the start.
 *
 * @param tripUpdateEmails   the host wants emails about bookings and trips
 * @param tipsAndOfferEmails the host agreed to tips and offers by email
 * @param mobileNumber       the host's verified mobile number in international format, {@code null} when none
 * @param tripUpdateTexts    the host wants text messages about bookings and trips on that number
 * @param closed             the host closed the account
 */
@Externalized("carsharing.hosts.host-contacts::#{hostId()}")
public record HostContactDetailsChanged(UUID eventId, Instant occurredAt, UUID hostId, String email, String firstName,
                                        String lastName, boolean tripUpdateEmails, boolean tipsAndOfferEmails,
                                        String mobileNumber, boolean tripUpdateTexts, boolean closed)
        implements DomainEvent {

    public static HostContactDetailsChanged of(UUID hostId, String email, String firstName, String lastName,
                                               boolean tripUpdateEmails, boolean tipsAndOfferEmails,
                                               String mobileNumber, boolean tripUpdateTexts, boolean closed) {
        return new HostContactDetailsChanged(UUID.randomUUID(), Instant.now(), hostId, email, firstName, lastName,
                tripUpdateEmails, tipsAndOfferEmails, mobileNumber, tripUpdateTexts, closed);
    }
}
