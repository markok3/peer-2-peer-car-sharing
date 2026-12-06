package com.carsharing.accounts.domain.exception;

import com.carsharing.accounts.domain.model.HostId;
import com.carsharing.shared.domain.NotFoundException;

public class HostAccountNotFoundException extends NotFoundException {

    public HostAccountNotFoundException(HostId id) {
        super("Host account", id);
    }
}
