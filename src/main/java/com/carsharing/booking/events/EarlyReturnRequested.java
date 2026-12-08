package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter of a trip under way asked to return the car on {@code returnDate}, before the booked return day
 * {@code bookedReturnDate}. The host accepts or declines.
 *
 * @param renterFirstName the renter's first name as the host knows it; may be {@code null}
 * @param message         the renter's note to the host; may be {@code null}
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record EarlyReturnRequested(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                   UUID hostId, LocalDate startDate, LocalDate returnDate,
                                   LocalDate bookedReturnDate, String renterFirstName, String message,
                                   String carName) implements DomainEvent {

    public static EarlyReturnRequested of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                          LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                          String renterFirstName, String message, String carName) {
        return new EarlyReturnRequested(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, returnDate, bookedReturnDate, renterFirstName, message, carName);
    }
}
