package com.carsharing.claims.events;

import com.carsharing.shared.domain.DomainEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A host filed a damage claim about a trip; the renter may accept or dispute it until {@code answerDueAt}.
 */
@Externalized("carsharing.claims.damage-claims::#{claimId()}")
public record DamageClaimFiled(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID listingId,
                               UUID hostId, UUID renterId, String carName, String hostName, BigDecimal claimedAmount,
                               String currency, Instant answerDueAt) implements DomainEvent {

    public static DamageClaimFiled of(UUID claimId, UUID bookingId, UUID listingId, UUID hostId, UUID renterId,
                                      String carName, String hostName, BigDecimal claimedAmount, String currency,
                                      Instant answerDueAt) {
        return new DamageClaimFiled(UUID.randomUUID(), Instant.now(), claimId, bookingId, listingId, hostId, renterId,
                carName, hostName, claimedAmount, currency, answerDueAt);
    }
}
