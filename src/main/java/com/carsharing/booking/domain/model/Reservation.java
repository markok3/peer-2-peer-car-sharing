package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;

/**
 * A period on a car's calendar held by a booking. Released reservations are kept for history
 * but no longer block the dates.
 */
public record Reservation(BookingId bookingId, DateRange period, boolean active) {

    public Reservation {
        Guard.notNull(bookingId, "bookingId");
        Guard.notNull(period, "period");
    }

    public static Reservation hold(BookingId bookingId, DateRange period) {
        return new Reservation(bookingId, period, true);
    }

    public Reservation release() {
        return new Reservation(bookingId, period, false);
    }

    public boolean blocks(DateRange other) {
        return active && period.overlaps(other);
    }
}
