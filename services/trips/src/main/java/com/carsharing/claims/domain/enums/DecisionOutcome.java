package com.carsharing.claims.domain.enums;

/** What our team decided about a disputed claim, from the amount approved: all of it, part of it or nothing. */
public enum DecisionOutcome {
    APPROVED,
    PARTLY_APPROVED,
    DENIED
}
