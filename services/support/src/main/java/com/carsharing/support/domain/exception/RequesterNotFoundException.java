package com.carsharing.support.domain.exception;

import com.carsharing.shared.domain.NotFoundException;

/** No renter or host account with this id. */
public class RequesterNotFoundException extends NotFoundException {

    public RequesterNotFoundException(Object id) {
        super("Account", id);
    }
}
