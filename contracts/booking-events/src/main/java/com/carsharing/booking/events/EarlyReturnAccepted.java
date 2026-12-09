package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host accepted the renter's request to return early: the car is now due on {@code returnDate} instead of
 * {@code bookedReturnDate}. Nothing is paid back and no day is freed yet: that happens when the trip ends on that day
 * ({@link TripEndedEarly}); if it doesn't, the early return is missed ({@link EarlyReturnMissed}).
 *
 * @param refund  what the host will give back for the unused days once the car is back; zero for nothing
 * @param message the host's note to the renter; may be {@code null}
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record EarlyReturnAccepted(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                  UUID hostId, LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                  Money refund, String message, String carName)
        implements DomainEvent {

    public static EarlyReturnAccepted of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                         LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                         Money refund, String message, String carName) {
        return new EarlyReturnAccepted(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, returnDate, bookedReturnDate, refund, message, carName);
    }
}
