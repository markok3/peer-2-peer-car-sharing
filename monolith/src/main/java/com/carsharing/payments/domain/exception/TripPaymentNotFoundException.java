package com.carsharing.payments.domain.exception;

import com.carsharing.payments.domain.model.BookingId;
import com.carsharing.payments.domain.model.TripPaymentId;
import com.carsharing.shared.domain.NotFoundException;

public class TripPaymentNotFoundException extends NotFoundException {

    public TripPaymentNotFoundException(TripPaymentId id) {
        super("Trip payment", id);
    }

    /** No payment of this renter for this booking. */
    public TripPaymentNotFoundException(BookingId bookingId) {
        super("Trip payment for booking", bookingId);
    }
}
