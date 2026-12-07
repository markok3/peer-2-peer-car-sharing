package com.carsharing.booking.domain.model;

import com.carsharing.booking.domain.enums.BookingMode;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * Booking's local copy of the host's rules that decide whether dates can be booked: how the car is booked, how much
 * notice the host needs and how short and how long a trip may be. Filled from Listing's events. Not the rental
 * policies (age, years of licence, mileage), which come later.
 */
@Embeddable
public record BookingTerms(
        @Enumerated(EnumType.STRING) BookingMode bookingMode,
        long advanceNoticeHours,
        int minTripDays,
        int maxTripDays
) {

    public BookingTerms {
        Guard.notNull(bookingMode, "bookingMode");
        Guard.isTrue(advanceNoticeHours >= 0, "advanceNoticeHours must not be negative");
        Guard.isTrue(minTripDays >= 1 && minTripDays <= maxTripDays, "trip lengths are not valid");
    }

    /** Calendars opened before Listing sent its terms: booked instantly, one day's notice, trips of 1 to 30 days. */
    public static BookingTerms standard() {
        return new BookingTerms(BookingMode.INSTANT, 24, 1, 30);
    }
}
