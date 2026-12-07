package com.carsharing.balances.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * A charged trip earned the host {@code netMinor} (the trip's price minus the platform fee); pending until 3 days
 * after the trip.
 */
public record HostEarningRecorded(UUID eventId, Instant occurredAt, UUID earningId, UUID hostId, UUID bookingId,
                                  long grossMinor, long feeMinor, long netMinor, String currency)
        implements DomainEvent {

    public static HostEarningRecorded of(UUID earningId, UUID hostId, UUID bookingId, long grossMinor, long feeMinor,
                                         long netMinor, String currency) {
        return new HostEarningRecorded(UUID.randomUUID(), Instant.now(), earningId, hostId, bookingId, grossMinor,
                feeMinor, netMinor, currency);
    }
}
