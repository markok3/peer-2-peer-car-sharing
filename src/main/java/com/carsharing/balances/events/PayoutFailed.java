package com.carsharing.balances.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/** A payout failed {@code attempts} times and is not tried again: staff must look at it. */
@Externalized("carsharing.balances.payouts::#{payoutId()}")
public record PayoutFailed(UUID eventId, Instant occurredAt, UUID payoutId, UUID hostId, UUID bookingId,
                           long amountMinor, String currency, int attempts, String reason) implements DomainEvent {

    public static PayoutFailed of(UUID payoutId, UUID hostId, UUID bookingId, long amountMinor, String currency,
                                  int attempts, String reason) {
        return new PayoutFailed(UUID.randomUUID(), Instant.now(), payoutId, hostId, bookingId, amountMinor, currency,
                attempts, reason);
    }
}
