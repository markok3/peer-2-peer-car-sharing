package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Staff lifted a suspension or termination (support v6, usually after an appeal): the host is back in the status
 * they had before (onboarding or active) and may list cars again; delisted cars stay delisted until the host lists
 * them again.
 *
 * @param reinstatedBy the staff member who lifted it
 * @param note         why, as the host reads it; may be {@code null}
 */
@Externalized("carsharing.hosts.host-accounts::#{hostId()}")
public record HostReinstated(UUID eventId, Instant occurredAt, UUID hostId, UUID reinstatedBy, String note)
        implements DomainEvent {

    public static HostReinstated of(UUID hostId, UUID reinstatedBy, String note) {
        return new HostReinstated(UUID.randomUUID(), Instant.now(), hostId, reinstatedBy, note);
    }
}
