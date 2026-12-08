package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The deposit's hold runs out soon and the bank refused to renew it without the renter (security deposit v1): they
 * are asked to renew it in the app before {@code holdUntil}; otherwise the deposit lapses.
 */
public record SecurityDepositRenewalFailed(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        String carName,
        long amountMinor,
        String currency,
        String reason,
        Instant holdUntil
) implements DomainEvent {

    public static SecurityDepositRenewalFailed of(UUID bookingId, UUID renterId, UUID hostId, String carName, long amountMinor, String currency, String reason, Instant holdUntil) {
        return new SecurityDepositRenewalFailed(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName, amountMinor, currency, reason, holdUntil);
    }
}
