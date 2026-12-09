package com.carsharing.booking.domain.exception;

import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.shared.domain.NotFoundException;

public class CarNotBookableException extends NotFoundException {

    public CarNotBookableException(ListingId id) {
        super("Bookable listing", id);
    }
}
