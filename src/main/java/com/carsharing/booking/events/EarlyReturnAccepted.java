package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The host accepted the renter's request to return early: the trip's return day is now {@code returnDate} (it was
 * {@code bookedReturnDate}). Booking frees the days in between on the car's calendar; Payments refunds {@code refund}
 * to the renter's card when it is more than zero.
 *
 * @param refund                 what the host gives back for the unused days; zero for nothing
 * @param message                the host's note to the renter; may be {@code null}
 * @param paymentAuthorizationId the renter's payment (Payments); {@code null} on bookings placed without one
 */
public record EarlyReturnAccepted(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                  UUID hostId, LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                  Money refund, String message, String carName, UUID paymentAuthorizationId)
        implements DomainEvent {

    public static EarlyReturnAccepted of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                         LocalDate startDate, LocalDate returnDate, LocalDate bookedReturnDate,
                                         Money refund, String message, String carName,
                                         UUID paymentAuthorizationId) {
        return new EarlyReturnAccepted(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, returnDate, bookedReturnDate, refund, message, carName, paymentAuthorizationId);
    }
}
