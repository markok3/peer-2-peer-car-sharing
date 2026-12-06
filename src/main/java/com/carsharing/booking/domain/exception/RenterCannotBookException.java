package com.carsharing.booking.domain.exception;

import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.shared.domain.BusinessRuleViolationException;

/**
 * Only active renter accounts with a verified driver's license, valid for the whole rental, can book.
 * Host accounts never appear in Booking's renters, so they get this too.
 */
public class RenterCannotBookException extends BusinessRuleViolationException {

    public RenterCannotBookException(RenterId id) {
        super("Renter %s cannot book: only renter accounts with a verified driver's license, valid for the whole rental, can book"
                .formatted(id));
    }
}
