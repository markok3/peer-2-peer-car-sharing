package com.carsharing.payments.domain.exception;

import com.carsharing.payments.domain.model.ClaimChargeId;
import com.carsharing.shared.domain.NotFoundException;

public class ClaimChargeNotFoundException extends NotFoundException {

    public ClaimChargeNotFoundException(ClaimChargeId id) {
        super("Payment of damage claim", id);
    }
}
