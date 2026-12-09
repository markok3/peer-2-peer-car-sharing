package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * An automatic charge of the renter's saved card for a damage claim failed (claims v3).
 *
 * @param reason      the bank's reason in words for the renter (also when no card could be charged)
 * @param nextTryAt   when the card is tried again; {@code null} after the last automatic try
 */
@Externalized("carsharing.payments.claim-charges::#{claimId()}")
public record ClaimAutoChargeFailed(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID renterId,
                                    UUID hostId, String carName, long amountMinor, String currency, String reason,
                                    Instant nextTryAt) implements DomainEvent {

    public static ClaimAutoChargeFailed of(UUID claimId, UUID bookingId, UUID renterId, UUID hostId, String carName,
                                           long amountMinor, String currency, String reason, Instant nextTryAt) {
        return new ClaimAutoChargeFailed(UUID.randomUUID(), Instant.now(), claimId, bookingId, renterId, hostId,
                carName, amountMinor, currency, reason, nextTryAt);
    }
}
