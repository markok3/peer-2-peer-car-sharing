package com.carsharing.shared.domain;

import java.util.Objects;

/**
 * Small helpers for validating invariants in value objects and aggregates. A broken invariant is a
 * {@link BusinessRuleViolationException} (422 for the client).
 */
public final class Guard {

    private Guard() {
    }

    public static <T> T notNull(T value, String name) {
        if (Objects.isNull(value)) {
            throw new BusinessRuleViolationException(name + " must not be null");
        }
        return value;
    }

    public static String notBlank(String value, String name) {
        if (Objects.isNull(value) || value.isBlank()) {
            throw new BusinessRuleViolationException(name + " must not be blank");
        }
        return value.strip();
    }

    public static void isTrue(boolean condition, String message) {
        if (!condition) {
            throw new BusinessRuleViolationException(message);
        }
    }
}
