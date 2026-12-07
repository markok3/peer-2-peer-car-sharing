package com.carsharing.shared.domain;

/**
 * An outside service the request needs (for example the SMS provider) could not be reached or failed. Nothing was
 * changed; the client gets 503 with this message and may try again.
 */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
