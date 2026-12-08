package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The deposit paid (part of) a damage claim (security deposit v1): {@code appliedMinor} goes to the host without a
 * fee (Balances), and the renter owes the rest of {@code claimOwedMinor} through the Resolution centre (Payments
 * opens it from this event).
 */
@Externalized("carsharing.payments.security-deposits::#{bookingId()}")
public record SecurityDepositApplied(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        UUID claimId,
        String carName,
        long claimOwedMinor,
        long appliedMinor,
        String currency,
        String chargeReference,
        Instant appliedAt
) implements DomainEvent {

    public static SecurityDepositApplied of(UUID bookingId, UUID renterId, UUID hostId, UUID claimId, String carName, long claimOwedMinor, long appliedMinor, String currency, String chargeReference, Instant appliedAt) {
        return new SecurityDepositApplied(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, claimId, carName, claimOwedMinor, appliedMinor, currency, chargeReference, appliedAt);
    }
}
