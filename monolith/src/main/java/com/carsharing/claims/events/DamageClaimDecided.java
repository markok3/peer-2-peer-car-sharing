package com.carsharing.claims.events;

import com.carsharing.shared.domain.DomainEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Our team decided a disputed damage claim. Final.
 *
 * @param outcome {@code APPROVED}, {@code PARTLY_APPROVED} or {@code DENIED}
 * @param reason  a {@code DecisionReason} name
 * @param note    the team's note to both sides
 */
@Externalized("carsharing.claims.damage-claims::#{claimId()}")
public record DamageClaimDecided(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID hostId,
                                 UUID renterId, String carName, String outcome, BigDecimal approvedAmount,
                                 BigDecimal claimedAmount, String currency, String reason, String note)
        implements DomainEvent {

    public static DamageClaimDecided of(UUID claimId, UUID bookingId, UUID hostId, UUID renterId, String carName,
                                        String outcome, BigDecimal approvedAmount, BigDecimal claimedAmount,
                                        String currency, String reason, String note) {
        return new DamageClaimDecided(UUID.randomUUID(), Instant.now(), claimId, bookingId, hostId, renterId, carName,
                outcome, approvedAmount, claimedAmount, currency, reason, note);
    }
}
