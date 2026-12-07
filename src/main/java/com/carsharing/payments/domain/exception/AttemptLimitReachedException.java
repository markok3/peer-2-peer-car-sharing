package com.carsharing.payments.domain.exception;

import com.carsharing.shared.domain.BusinessRuleViolationException;
import java.time.Instant;
import lombok.Getter;

/** A renter tried something too often in the last hour (abuse guard); the client gets 429 with Retry-After. */
@Getter
public abstract class AttemptLimitReachedException extends BusinessRuleViolationException {

    private final Instant retryAt;

    protected AttemptLimitReachedException(String message, Instant retryAt) {
        super(message);
        this.retryAt = retryAt;
    }
}
