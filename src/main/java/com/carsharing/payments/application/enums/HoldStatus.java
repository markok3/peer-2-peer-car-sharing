package com.carsharing.payments.application.enums;

/** The state of a hold at the payment provider, in Payments' words. */
public enum HoldStatus {
    /** The bank wants the renter to confirm (3-D Secure) in the browser. */
    ACTION_REQUIRED,
    /** The provider is still working on it (rare for cards); ask again later. */
    PROCESSING,
    /** The amount is held and can be charged. */
    AUTHORIZED,
    /** The amount was charged. */
    CAPTURED,
    /** The hold was released. */
    CANCELED,
    /** The bank refused, or the renter did not confirm. */
    FAILED
}
