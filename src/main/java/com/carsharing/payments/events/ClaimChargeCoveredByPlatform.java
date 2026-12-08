package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter didn't pay a damage claim, so the platform pays the host from its protection fund (claims v3). The
 * renter still owes it: when they pay, {@link ClaimChargePaid#coveredByPlatform()} says the money goes back to the
 * fund.
 */
@Externalized("carsharing.payments.claim-charges::#{claimId()}")
public record ClaimChargeCoveredByPlatform(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId,
                                           UUID renterId, UUID hostId, String carName, long amountMinor,
                                           String currency, Instant coveredAt) implements DomainEvent {

    public static ClaimChargeCoveredByPlatform of(UUID claimId, UUID bookingId, UUID renterId, UUID hostId,
                                                  String carName, long amountMinor, String currency,
                                                  Instant coveredAt) {
        return new ClaimChargeCoveredByPlatform(UUID.randomUUID(), Instant.now(), claimId, bookingId, renterId,
                hostId, carName, amountMinor, currency, coveredAt);
    }
}
