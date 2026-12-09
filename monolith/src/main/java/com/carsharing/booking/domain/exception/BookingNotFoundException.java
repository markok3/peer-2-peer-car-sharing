package com.carsharing.booking.domain.exception;

import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.shared.domain.NotFoundException;

public class BookingNotFoundException extends NotFoundException {

    public BookingNotFoundException(BookingId id) {
        super("Booking", id);
    }
}
