package com.carsharing.shared.domain;

/**
 * The acting account is not allowed to perform the operation (for example, editing someone else's listing).
 */
public class ForbiddenOperationException extends DomainException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
