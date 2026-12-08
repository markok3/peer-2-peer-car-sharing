package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Staff terminated the host account (support v6): Listing delists the host's cars, and only an appeal before
 * {@code appealUntil} can bring it back ({@link HostReinstated}).
 *
 * @param reason    a {@code RestrictionReason}
 * @param statement the statement of reasons the host reads
 * @param decidedBy the staff member who decided
 */
@Externalized("carsharing.hosts.host-accounts::#{hostId()}")
public record HostTerminated(UUID eventId, Instant occurredAt, UUID hostId, String reason, String statement,
                               UUID decidedBy, Instant appealUntil) implements DomainEvent {

    public static HostTerminated of(UUID hostId, String reason, String statement, UUID decidedBy,
                                      Instant appealUntil) {
        return new HostTerminated(UUID.randomUUID(), Instant.now(), hostId, reason, statement, decidedBy,
                appealUntil);
    }
}
