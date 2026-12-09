package com.carsharing.payments.application.port;

/** The payment provider could not be reached or answered with an error that is not the customer's (HTTP 503). */
public class PaymentProviderUnavailableException extends RuntimeException {

    public PaymentProviderUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
