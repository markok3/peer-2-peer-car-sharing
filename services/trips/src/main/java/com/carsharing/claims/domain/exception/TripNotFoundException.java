package com.carsharing.claims.domain.exception;

import com.carsharing.claims.domain.model.BookingId;
import com.carsharing.shared.domain.NotFoundException;

/** Booking knows no such booking. */
public class TripNotFoundException extends NotFoundException {

    public TripNotFoundException(BookingId bookingId) {
        super("Trip", bookingId);
    }
}
