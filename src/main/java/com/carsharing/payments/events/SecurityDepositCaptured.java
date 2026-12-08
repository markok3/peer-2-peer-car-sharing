package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Money was taken from the deposit's hold at the provider (security deposit v1): to pay a damage claim, or to secure
 * an open claim before the hold ran out. Balances books it as renters' money held ({@code RENTER_DEPOSITS}); {@code
 * chargeReference} is the charge at the provider (opaque), for the host's transfer and the reconciliation.
 */
@Externalized("carsharing.payments.security-deposits::#{bookingId()}")
public record SecurityDepositCaptured(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        UUID claimId,
        long amountMinor,
        String currency,
        String chargeReference,
        Instant capturedAt
) implements DomainEvent {

    public static SecurityDepositCaptured of(UUID bookingId, UUID renterId, UUID hostId, UUID claimId, long amountMinor, String currency, String chargeReference, Instant capturedAt) {
        return new SecurityDepositCaptured(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, claimId, amountMinor, currency, chargeReference, capturedAt);
    }
}
