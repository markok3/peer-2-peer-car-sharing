package com.carsharing.payments.application.port;

/** A webhook request that is not signed by the provider, or not recently (HTTP 400, nothing is done). */
public class InvalidWebhookException extends RuntimeException {

    public InvalidWebhookException(String message) {
        super(message);
    }
}
