package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** The renter withdrew their request to return on {@code returnDate} before the host answered. */
public record EarlyReturnWithdrawn(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                   UUID hostId, LocalDate startDate, LocalDate returnDate,
                                   LocalDate bookedReturnDate, String carName) implements DomainEvent {

    public static EarlyReturnWithdrawn of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                          LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                          String carName) {
        return new EarlyReturnWithdrawn(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, returnDate, bookedReturnDate, carName);
    }
}
