package com.carsharing.shared.domain;

/**
 * The requested aggregate does not exist (or was soft-deleted).
 */
public class NotFoundException extends DomainException {

    public NotFoundException(String aggregate, Object id) {
        super("%s %s was not found".formatted(aggregate, id));
    }
}
