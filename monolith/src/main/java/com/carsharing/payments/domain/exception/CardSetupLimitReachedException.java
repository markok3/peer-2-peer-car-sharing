package com.carsharing.payments.domain.exception;

import java.time.Instant;

/** The renter started too many card setups in the last hour (card-testing guard). */
public class CardSetupLimitReachedException extends AttemptLimitReachedException {

    public CardSetupLimitReachedException(Instant retryAt) {
        super("You've tried to add a card too many times. Please try again in an hour.", retryAt);
    }
}
