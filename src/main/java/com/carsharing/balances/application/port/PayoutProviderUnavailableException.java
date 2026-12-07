package com.carsharing.balances.application.port;

/** The payout provider could not be reached or failed. Answered with 503; jobs try again on their next run. */
public class PayoutProviderUnavailableException extends RuntimeException {

    public PayoutProviderUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
