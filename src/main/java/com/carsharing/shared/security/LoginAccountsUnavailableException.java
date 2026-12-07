package com.carsharing.shared.security;

/**
 * The identity provider could not be reached or answered with an error that is not the caller's fault. The client
 * gets 503 and may try again.
 */
public class LoginAccountsUnavailableException extends RuntimeException {

    public LoginAccountsUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
