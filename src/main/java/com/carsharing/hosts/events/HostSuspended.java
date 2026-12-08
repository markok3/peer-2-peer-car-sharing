package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Staff suspended the host account: Listing reacts by delisting the host's cars.
 * <p>
 * Support v6 added the statement of reasons: {@code reason} (a {@code RestrictionReason}), {@code statement} (what
 * the host reads), {@code decidedBy} (staff id) and {@code appealUntil}. All four are {@code null} on events from
 * before v6.
 */
@Externalized("carsharing.hosts.host-accounts::#{hostId()}")
public record HostSuspended(UUID eventId, Instant occurredAt, UUID hostId, String reason, String statement,
                              UUID decidedBy, Instant appealUntil) implements DomainEvent {

    public static HostSuspended of(UUID hostId, String reason, String statement, UUID decidedBy,
                                     Instant appealUntil) {
        return new HostSuspended(UUID.randomUUID(), Instant.now(), hostId, reason, statement, decidedBy,
                appealUntil);
    }
}
