package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter brought the car back and ended the trip on the early return day the host agreed to: the trip now ends
 * on {@code returnDate} (it was booked until {@code bookedReturnDate}). Booking frees the days from {@code returnDate}
 * on the car's calendar; Payments refunds {@code refund} to the renter's card when it is more than zero. Published
 * just before {@link BookingCompleted}.
 *
 * @param refund                 what the host gives back for the unused days; zero for nothing
 * @param paymentAuthorizationId the renter's payment (Payments); {@code null} on bookings placed without one
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record TripEndedEarly(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                             UUID hostId, LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                             Money refund, String carName, UUID paymentAuthorizationId)
        implements DomainEvent {

    public static TripEndedEarly of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, LocalDate startDate,
                                    LocalDate returnDate, LocalDate bookedReturnDate, Money refund, String carName,
                                    UUID paymentAuthorizationId) {
        return new TripEndedEarly(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId, startDate,
                returnDate, bookedReturnDate, refund, carName, paymentAuthorizationId);
    }
}
