package com.carsharing.payments.application.enums;

/** The state of a refund at the payment provider, in Payments' words. */
public enum RefundOutcome {
    /** The provider is paying it back (cards: usually a few days until the renter sees it). */
    PENDING,
    SUCCEEDED,
    /** The bank refused it, or the provider cancelled it. */
    FAILED
}
