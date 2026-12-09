package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The deposit's hold ran out at the card network before it could be renewed or used (security deposit v1): nothing
 * is held any more. A damage claim is then collected the usual way; when the claim was already settled ({@code
 * claimOwedMinor} not {@code null}), Payments opens it from this event.
 */
public record SecurityDepositLapsed(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        String carName,
        long amountMinor,
        String currency,
        UUID claimId,
        Long claimOwedMinor
) implements DomainEvent {

    public static SecurityDepositLapsed of(UUID bookingId, UUID renterId, UUID hostId, String carName, long amountMinor, String currency, UUID claimId, Long claimOwedMinor) {
        return new SecurityDepositLapsed(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName, amountMinor, currency, claimId, claimOwedMinor);
    }
}
