package com.carsharing.support.domain.exception;

import com.carsharing.shared.domain.NotFoundException;

/** No such case, or not one the caller may see. */
public class SupportCaseNotFoundException extends NotFoundException {

    public SupportCaseNotFoundException(Object id) {
        super("Support request", id);
    }
}
