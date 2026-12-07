package com.carsharing.payments.application.port;

import com.carsharing.shared.domain.BusinessRuleViolationException;

/** The card setup was not confirmed by the bank, or it is not this renter's (HTTP 422). */
public class CardSetupNotConfirmedException extends BusinessRuleViolationException {

    public CardSetupNotConfirmedException(String message) {
        super(message);
    }
}
