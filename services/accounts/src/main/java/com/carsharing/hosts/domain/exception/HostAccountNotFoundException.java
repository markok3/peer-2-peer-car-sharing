package com.carsharing.hosts.domain.exception;

import com.carsharing.hosts.domain.model.HostId;
import com.carsharing.shared.domain.NotFoundException;

public class HostAccountNotFoundException extends NotFoundException {

    public HostAccountNotFoundException(HostId id) {
        super("Host account", id);
    }
}
