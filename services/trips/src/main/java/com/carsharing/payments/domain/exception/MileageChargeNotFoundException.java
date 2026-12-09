package com.carsharing.payments.domain.exception;

import com.carsharing.payments.domain.model.MileageChargeId;
import com.carsharing.shared.domain.NotFoundException;

public class MileageChargeNotFoundException extends NotFoundException {

    public MileageChargeNotFoundException(MileageChargeId id) {
        super("Charge for extra kilometres of trip", id);
    }
}
