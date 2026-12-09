package com.carsharing.listing.domain.exception;

import com.carsharing.listing.domain.model.HostId;
import com.carsharing.shared.domain.ForbiddenOperationException;

public class NotAHostException extends ForbiddenOperationException {

    public NotAHostException(HostId id) {
        super("%s is not an active host account; only host accounts can list cars".formatted(id));
    }
}
