package com.carsharing.shared.domain;

/**
 * A business rule (invariant) would be broken by the requested change.
 */
public class BusinessRuleViolationException extends DomainException {

    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
