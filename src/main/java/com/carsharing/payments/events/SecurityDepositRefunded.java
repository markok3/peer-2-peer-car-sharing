package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Money taken from the deposit that the claim didn't need went back to the renter's card (security deposit v1).
 * {@code refundReference}: the refund at the provider (opaque), for the reconciliation.
 */
@Externalized("carsharing.payments.security-deposits::#{bookingId()}")
public record SecurityDepositRefunded(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        UUID claimId,
        long amountMinor,
        String currency,
        String refundReference,
        Instant refundedAt
) implements DomainEvent {

    public static SecurityDepositRefunded of(UUID bookingId, UUID renterId, UUID hostId, UUID claimId, long amountMinor, String currency, String refundReference, Instant refundedAt) {
        return new SecurityDepositRefunded(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, claimId, amountMinor, currency, refundReference, refundedAt);
    }
}
