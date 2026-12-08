package com.carsharing.inspections.domain.exception;

import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.shared.domain.NotFoundException;

/** Trip inspections has no copy of such a trip: Booking never confirmed it (or its event has not arrived yet). */
public class TripNotFoundException extends NotFoundException {

    public TripNotFoundException(BookingId bookingId) {
        super("Trip", bookingId);
    }
}
