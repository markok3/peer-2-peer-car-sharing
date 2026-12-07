package com.carsharing.balances.application.port;

/** A webhook that is not the payout provider's (bad or stale signature) or can't be read. Answered with 400. */
public class InvalidWebhookException extends RuntimeException {

    public InvalidWebhookException(String message) {
        super(message);
    }
}
