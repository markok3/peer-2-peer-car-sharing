package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter ended the trip and returned the car. {@code hostId} and {@code carName} are {@code null} in events
 * published before booking plan v5.
 * <p>
 * Extra mileage v1: {@code mileage} is how far the trip went and what the renter owes for kilometres over the
 * allowance (Payments charges it); {@code null} when the inspections recorded no odometer readings and in events from
 * before.
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record BookingCompleted(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                               UUID hostId, String carName, TripMileage mileage) implements DomainEvent {

    public static BookingCompleted of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, String carName,
                                      TripMileage mileage) {
        return new BookingCompleted(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                carName, mileage);
    }
}
