package com.carsharing.shared.security;

import com.carsharing.shared.domain.ServiceUnavailableException;

/**
 * The identity provider could not be reached or answered with an error that is not the caller's fault. The client
 * gets 503 (the shared handler of {@link ServiceUnavailableException}) and may try again; what went wrong is the
 * detail, for the log. Since migration step 10 it lives with Renters and Hosts (the accounts service), not in the
 * platform library.
 */
public class LoginAccountsUnavailableException extends ServiceUnavailableException {

    private static final String FOR_THE_CLIENT = "We couldn't save this change right now. Please try again in a moment.";

    /** What went wrong, for the log only (the cause stays the provider's own exception, so callers can inspect it). */
    private final String detail;

    public LoginAccountsUnavailableException(String detail, Throwable cause) {
        super(FOR_THE_CLIENT, cause);
        this.detail = detail;
    }

    public String getDetail() {
        return detail;
    }

    @Override
    public String toString() {
        return getClass().getName() + ": " + detail;
    }
}
