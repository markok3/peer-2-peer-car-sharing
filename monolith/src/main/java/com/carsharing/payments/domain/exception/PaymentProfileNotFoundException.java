package com.carsharing.payments.domain.exception;

import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.shared.domain.NotFoundException;

/** The renter has not saved a card yet. */
public class PaymentProfileNotFoundException extends NotFoundException {

    public PaymentProfileNotFoundException(RenterId id) {
        super("Payment profile", id);
    }
}
