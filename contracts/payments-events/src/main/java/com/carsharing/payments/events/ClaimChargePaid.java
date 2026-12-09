package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter paid what they owe for a damage claim (claims v2). Balances credits the host with all of it (no platform
 * fee on damage money); Support solves the claim's case. {@code chargeReference}: the charged money at the provider
 * (opaque), the source of the host's payout and how the reconciliation finds it.
 * <p>
 * Claims v3: {@code automatic} when the saved card was charged without the renter (they agreed at checkout);
 * {@code coveredByPlatform} when the platform had already paid the host ({@link ClaimChargeCoveredByPlatform}), so the
 * money goes back to the protection fund instead of to the host again.
 * <p>
 * Security deposit v1: {@code amountMinor} is what the renter's card paid (0 when the trip's security deposit paid all of
 * it), {@code depositMinor} what the deposit paid (it reached the host through {@code SecurityDepositApplied}).
 */
@Externalized("carsharing.payments.claim-charges::#{claimId()}")
public record ClaimChargePaid(UUID eventId, Instant occurredAt, UUID claimId, UUID bookingId, UUID renterId,
                              UUID hostId, String carName, long amountMinor, String currency, String chargeReference,
                              Instant paidAt, boolean automatic, boolean coveredByPlatform, long depositMinor)
        implements DomainEvent {

    public static ClaimChargePaid of(UUID claimId, UUID bookingId, UUID renterId, UUID hostId, String carName,
                                     long amountMinor, String currency, String chargeReference, Instant paidAt,
                                     boolean automatic, boolean coveredByPlatform, long depositMinor) {
        return new ClaimChargePaid(UUID.randomUUID(), Instant.now(), claimId, bookingId, renterId, hostId, carName,
                amountMinor, currency, chargeReference, paidAt, automatic, coveredByPlatform, depositMinor);
    }
}
