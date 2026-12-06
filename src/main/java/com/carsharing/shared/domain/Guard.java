package com.carsharing.shared.domain;

/**
 * Small helpers for validating invariants in value objects and aggregates.
 */
public final class Guard {

    private Guard() {
    }

    public static <T> T notNull(T value, String name) {
        if (value == null) {
            throw new BusinessRuleViolationException(name + " must not be null");
        }
        return value;
    }

    public static String notBlank(String value, String name) {
        if (value == null || value.isBlank()) {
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
