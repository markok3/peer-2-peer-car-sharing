package com.carsharing.payments.domain.exception;

import java.time.Instant;

/** The renter started too many trip payments (holds on their cards) in the last hour. */
public class TripPaymentLimitReachedException extends AttemptLimitReachedException {

    public TripPaymentLimitReachedException(Instant retryAt) {
        super("You've tried to pay too many times. Please try again in an hour.", retryAt);
    }
}
