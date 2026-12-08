package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Staff suspended the renter account: it can no longer book.
 * <p>
 * Support v6 added the statement of reasons: {@code reason} (a {@code RestrictionReason}), {@code statement} (what
 * the renter reads), {@code decidedBy} (staff id) and {@code appealUntil}. All four are {@code null} on events from
 * before v6.
 */
@Externalized("carsharing.renters.renter-accounts::#{renterId()}")
public record RenterSuspended(UUID eventId, Instant occurredAt, UUID renterId, String reason, String statement,
                              UUID decidedBy, Instant appealUntil) implements DomainEvent {

    public static RenterSuspended of(UUID renterId, String reason, String statement, UUID decidedBy,
                                     Instant appealUntil) {
        return new RenterSuspended(UUID.randomUUID(), Instant.now(), renterId, reason, statement, decidedBy,
                appealUntil);
    }
}
