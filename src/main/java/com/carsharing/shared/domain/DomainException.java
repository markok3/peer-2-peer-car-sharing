package com.carsharing.shared.domain;

/**
 * Base class for all exceptions raised by domain and application code.
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }
}
