package com.carsharing.balances.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** A host's earning was sent to their payout account; the provider pays their bank on its own schedule. */
public record PayoutSent(UUID eventId, Instant occurredAt, UUID payoutId, UUID hostId, UUID bookingId,
                         long amountMinor, String currency) implements DomainEvent {

    public static PayoutSent of(UUID payoutId, UUID hostId, UUID bookingId, long amountMinor, String currency) {
        return new PayoutSent(UUID.randomUUID(), Instant.now(), payoutId, hostId, bookingId, amountMinor, currency);
    }
}
