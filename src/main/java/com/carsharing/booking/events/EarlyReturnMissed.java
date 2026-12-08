package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The early return the host agreed to did not happen: {@code returnDate} passed with the trip still under way. Nothing
 * is refunded and the trip keeps its booked return day, {@code bookedReturnDate}; the renter may ask again.
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record EarlyReturnMissed(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                UUID hostId, LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                String carName)
        implements DomainEvent {

    public static EarlyReturnMissed of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                       LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                       String carName) {
        return new EarlyReturnMissed(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, returnDate, bookedReturnDate, carName);
    }
}
