package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host declined the renter's request to return on {@code returnDate}: the trip still ends on
 * {@code bookedReturnDate}.
 *
 * @param message the host's note to the renter; may be {@code null}
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record EarlyReturnDeclined(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                  UUID hostId, LocalDate startDate, LocalDate returnDate,
                                  LocalDate bookedReturnDate, String message, String carName)
        implements DomainEvent {

    public static EarlyReturnDeclined of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                         LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                         String message, String carName) {
        return new EarlyReturnDeclined(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, returnDate, bookedReturnDate, message, carName);
    }
}
