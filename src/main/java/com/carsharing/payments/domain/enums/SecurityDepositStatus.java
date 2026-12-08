package com.carsharing.payments.domain.enums;

/**
 * Where a trip's security deposit is (security deposit v1). {@code AWAITING_HOLD → (ACTION_REQUIRED) → HELD}, then
 * {@code RELEASED}, or for a damage claim {@code CAPTURING → APPLIED} (or {@code CHARGED} while the claim is still
 * open), or {@code LAPSED} when the card network let the hold go first; {@code CANCELLED} with the booking.
 */
public enum SecurityDepositStatus {
    /** The renter hasn't left it on their card yet. */
    AWAITING_HOLD,
    /** The bank wants the renter to confirm the hold (3-D Secure). */
    ACTION_REQUIRED,
    /** Held on the renter's card. */
    HELD,
    /** Money is being taken from the hold at the provider. */
    CAPTURING,
    /** Taken to secure an open damage claim before the hold ran out; what the claim doesn't need goes back. */
    CHARGED,
    /** It paid (part of) a damage claim; what wasn't needed went back. Final. */
    APPLIED,
    /** Let go: no claim, the booking was cancelled or the claim needed nothing. Final. */
    RELEASED,
    /** The hold ran out before it could be renewed or used. Final. */
    LAPSED,
    /** The booking was cancelled before the hold was placed. Final. */
    CANCELLED;

    public boolean isFinal() {
        return this == APPLIED || this == RELEASED || this == LAPSED || this == CANCELLED;
    }
}
