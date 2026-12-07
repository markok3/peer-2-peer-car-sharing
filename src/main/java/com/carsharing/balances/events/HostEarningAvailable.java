package com.carsharing.balances.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** A host's earning was released: it can be paid out now. */
public record HostEarningAvailable(UUID eventId, Instant occurredAt, UUID earningId, UUID hostId, UUID bookingId,
                                   long amountMinor, String currency) implements DomainEvent {

    public static HostEarningAvailable of(UUID earningId, UUID hostId, UUID bookingId, long amountMinor,
                                          String currency) {
        return new HostEarningAvailable(UUID.randomUUID(), Instant.now(), earningId, hostId, bookingId, amountMinor,
                currency);
    }
}
