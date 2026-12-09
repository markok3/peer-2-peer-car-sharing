package com.carsharing.claims.events;

import com.carsharing.shared.domain.DomainEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter answered a damage claim, or let the answer window pass.
 *
 * @param answer {@code ACCEPTED} (final: settlement follows), {@code DISPUTED} or {@code NO_ANSWER} (both send the
 *               claim to our team for a decision)
 */
@Externalized("carsharing.claims.damage-claims::#{claimId()}")
public record DamageClaimAnswered(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID hostId,
                                  UUID renterId, String carName, String renterName, String answer,
                                  BigDecimal claimedAmount, String currency) implements DomainEvent {

    public static DamageClaimAnswered of(UUID claimId, UUID bookingId, UUID hostId, UUID renterId, String carName,
                                         String renterName, String answer, BigDecimal claimedAmount,
                                         String currency) {
        return new DamageClaimAnswered(UUID.randomUUID(), Instant.now(), claimId, bookingId, hostId, renterId,
                carName, renterName, answer, claimedAmount, currency);
    }
}
