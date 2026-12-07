package com.carsharing.support.domain.exception;

import com.carsharing.shared.domain.NotFoundException;

/** No staff member with this id has opened the support console yet. */
public class SupportAgentNotFoundException extends NotFoundException {

    public SupportAgentNotFoundException(Object id) {
        super("Support agent", id);
    }
}
