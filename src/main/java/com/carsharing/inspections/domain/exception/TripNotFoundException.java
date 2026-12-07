package com.carsharing.inspections.domain.exception;

import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.shared.domain.NotFoundException;

/** Booking knows no such trip. */
public class TripNotFoundException extends NotFoundException {

    public TripNotFoundException(BookingId bookingId) {
        super("Trip", bookingId);
    }
}
