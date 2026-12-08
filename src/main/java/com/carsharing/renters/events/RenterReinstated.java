package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Staff lifted a suspension or termination (support v6, usually after an appeal): the renter may book again as
 * before, if their license is still valid.
 *
 * @param reinstatedBy the staff member who lifted it
 * @param note         why, as the renter reads it; may be {@code null}
 */
@Externalized("carsharing.renters.renter-accounts::#{renterId()}")
public record RenterReinstated(UUID eventId, Instant occurredAt, UUID renterId, UUID reinstatedBy, String note)
        implements DomainEvent {

    public static RenterReinstated of(UUID renterId, UUID reinstatedBy, String note) {
        return new RenterReinstated(UUID.randomUUID(), Instant.now(), renterId, reinstatedBy, note);
    }
}
