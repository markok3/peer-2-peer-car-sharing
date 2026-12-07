package com.carsharing.support.domain.exception;

import com.carsharing.shared.domain.NotFoundException;

/** Booking knows no such trip. */
public class TripNotFoundException extends NotFoundException {

    public TripNotFoundException(Object id) {
        super("Trip", id);
    }
}
