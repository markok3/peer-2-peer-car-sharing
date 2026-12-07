package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The renter ended the trip and returned the car. {@code hostId} and {@code carName} are {@code null} in events
 * published before booking plan v5.
 */
public record BookingCompleted(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                               UUID hostId, String carName) implements DomainEvent {

    public static BookingCompleted of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, String carName) {
        return new BookingCompleted(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                carName);
    }
}
