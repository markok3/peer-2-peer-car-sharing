package com.carsharing.accounts.domain.exception;

import com.carsharing.accounts.domain.model.Email;
import com.carsharing.shared.domain.BusinessRuleViolationException;

public class EmailAlreadyRegisteredException extends BusinessRuleViolationException {

    public EmailAlreadyRegisteredException(Email email) {
        super("An account with email %s is already registered".formatted(email.value()));
    }
}
