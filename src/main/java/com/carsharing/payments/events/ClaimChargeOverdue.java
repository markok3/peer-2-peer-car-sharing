package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A damage claim wasn't paid in time (claims v3): the renter can't book until it is.
 *
 * @param autoCharge whether the renter's saved card is charged now (they agreed to it at checkout)
 */
@Externalized("carsharing.payments.claim-charges::#{claimId()}")
public record ClaimChargeOverdue(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID renterId,
                                 UUID hostId, String carName, long amountMinor, String currency, boolean autoCharge)
        implements DomainEvent {

    public static ClaimChargeOverdue of(UUID claimId, UUID bookingId, UUID renterId, UUID hostId, String carName,
                                        long amountMinor, String currency, boolean autoCharge) {
        return new ClaimChargeOverdue(UUID.randomUUID(), Instant.now(), claimId, bookingId, renterId, hostId, carName,
                amountMinor, currency, autoCharge);
    }
}
