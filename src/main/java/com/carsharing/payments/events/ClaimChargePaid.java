package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The renter paid what they owe for a damage claim (claims v2). Balances credits the host with all of it (no platform
 * fee on damage money); Support solves the claim's case. {@code chargeReference}: the charged money at the provider
 * (opaque), the source of the host's payout and how the reconciliation finds it.
 */
public record ClaimChargePaid(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID renterId,
                              UUID hostId, String carName, long amountMinor, String currency, String chargeReference,
                              Instant paidAt) implements DomainEvent {

    public static ClaimChargePaid of(UUID claimId, UUID bookingId, UUID renterId, UUID hostId, String carName,
                                     long amountMinor, String currency, String chargeReference, Instant paidAt) {
        return new ClaimChargePaid(UUID.randomUUID(), Instant.now(), claimId, bookingId, renterId, hostId, carName,
                amountMinor, currency, chargeReference, paidAt);
    }
}
