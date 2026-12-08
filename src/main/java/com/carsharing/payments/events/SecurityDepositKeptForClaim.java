package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The host filed a damage claim before the deposit was released (security deposit v1): the hold stays on the
 * renter's card until the claim is settled.
 */
public record SecurityDepositKeptForClaim(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        UUID claimId,
        String carName,
        long amountMinor,
        String currency
) implements DomainEvent {

    public static SecurityDepositKeptForClaim of(UUID bookingId, UUID renterId, UUID hostId, UUID claimId, String carName, long amountMinor, String currency) {
        return new SecurityDepositKeptForClaim(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, claimId, carName, amountMinor, currency);
    }
}
