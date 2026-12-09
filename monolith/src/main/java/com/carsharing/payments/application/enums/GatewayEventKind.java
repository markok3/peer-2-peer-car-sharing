package com.carsharing.payments.application.enums;

/** What a verified provider webhook event means for Payments. */
public enum GatewayEventKind {
    HOLD_SUCCEEDED,
    HOLD_FAILED,
    HOLD_CANCELED,
    CHARGE_SUCCEEDED,
    REFUND_UPDATED,
    /** A dispute of a charge was opened, changed or decided. */
    DISPUTE_CHANGED,
    /** Verified, but nothing Payments acts on. */
    IGNORED
}
