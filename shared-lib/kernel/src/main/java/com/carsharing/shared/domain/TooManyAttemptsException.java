package com.carsharing.shared.domain;

import java.time.Duration;

/**
 * The caller tried something too often in a short time (for example a wrong current password) and has to wait.
 * The client gets 429 with a {@code Retry-After} header.
 */
public class TooManyAttemptsException extends DomainException {

    private final Duration retryAfter;

    public TooManyAttemptsException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
