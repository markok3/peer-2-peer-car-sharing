package com.carsharing.claims.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host took a damage claim back before our team decided it.
 */
@Externalized("carsharing.claims.damage-claims::#{claimId()}")
public record DamageClaimWithdrawn(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID hostId,
                                   UUID renterId, String carName) implements DomainEvent {

    public static DamageClaimWithdrawn of(UUID claimId, UUID bookingId, UUID hostId, UUID renterId, String carName) {
        return new DamageClaimWithdrawn(UUID.randomUUID(), Instant.now(), claimId, bookingId, hostId, renterId,
                carName);
    }
}
