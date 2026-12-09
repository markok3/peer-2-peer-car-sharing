package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Staff terminated the renter account (support v6): it can no longer book, and only an appeal before
 * {@code appealUntil} can bring it back ({@link RenterReinstated}).
 *
 * @param reason    a {@code RestrictionReason}
 * @param statement the statement of reasons the renter reads
 * @param decidedBy the staff member who decided
 */
@Externalized("carsharing.renters.renter-accounts::#{renterId()}")
public record RenterTerminated(UUID eventId, Instant occurredAt, UUID renterId, String reason, String statement,
                               UUID decidedBy, Instant appealUntil) implements DomainEvent {

    public static RenterTerminated of(UUID renterId, String reason, String statement, UUID decidedBy,
                                      Instant appealUntil) {
        return new RenterTerminated(UUID.randomUUID(), Instant.now(), renterId, reason, statement, decidedBy,
                appealUntil);
    }
}
