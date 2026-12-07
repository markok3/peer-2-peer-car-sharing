package com.carsharing.payments.domain.exception;

import com.carsharing.shared.domain.BusinessRuleViolationException;
import java.time.Instant;
import lombok.Getter;

/** The renter started too many card setups in the last hour (card-testing guard). */
@Getter
public class CardSetupLimitReachedException extends BusinessRuleViolationException {

    private final Instant retryAt;

    public CardSetupLimitReachedException(Instant retryAt) {
        super("You've tried to add a card too many times. Please try again in an hour.");
        this.retryAt = retryAt;
    }
}
