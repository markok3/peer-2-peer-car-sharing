package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/** A damage claim is still unpaid long after it was due (claims v3): our team should consider suspending the renter. */
@Externalized("carsharing.payments.claim-charges::#{claimId()}")
public record ClaimChargeEscalated(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID renterId,
                                   UUID hostId, String carName, long amountMinor, String currency, Instant dueSince)
        implements DomainEvent {

    public static ClaimChargeEscalated of(UUID claimId, UUID bookingId, UUID renterId, UUID hostId, String carName,
                                          long amountMinor, String currency, Instant dueSince) {
        return new ClaimChargeEscalated(UUID.randomUUID(), Instant.now(), claimId, bookingId, renterId, hostId,
                carName, amountMinor, currency, dueSince);
    }
}
