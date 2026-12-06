package com.carsharing.accounts.domain.exception;

import com.carsharing.accounts.domain.model.RenterId;
import com.carsharing.shared.domain.NotFoundException;

public class RenterAccountNotFoundException extends NotFoundException {

    public RenterAccountNotFoundException(RenterId id) {
        super("Renter account", id);
    }
}
