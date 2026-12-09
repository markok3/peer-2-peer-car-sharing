package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/** The renter picked up the car and started the trip. */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record TripStarted(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                          UUID hostId, LocalDate startDate, LocalDate endDate, String carName)
        implements DomainEvent {

    public static TripStarted of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, LocalDate startDate,
                                 LocalDate endDate, String carName) {
        return new TripStarted(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId, startDate,
                endDate, carName);
    }
}
