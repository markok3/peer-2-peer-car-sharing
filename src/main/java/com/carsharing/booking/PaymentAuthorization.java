package com.carsharing.booking;

import com.carsharing.shared.domain.Money;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A payment hold as Booking needs to see it. Plain values only.
 *
 * @param authorized      the card's bank authorized the amount and the hold can still be charged
 * @param linkedBookingId the booking already placed with this hold, or {@code null}
 */
public record PaymentAuthorization(UUID authorizationId, UUID renterId, UUID listingId, LocalDate startDate,
                                   LocalDate endDate, Money amount, boolean authorized, UUID linkedBookingId) {
}
