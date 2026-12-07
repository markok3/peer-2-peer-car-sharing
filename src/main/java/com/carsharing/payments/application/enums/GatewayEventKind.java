package com.carsharing.payments.application.enums;

/** What a verified provider webhook event means for Payments. */
public enum GatewayEventKind {
    HOLD_SUCCEEDED,
    HOLD_FAILED,
    HOLD_CANCELED,
    CHARGE_SUCCEEDED,
    REFUND_UPDATED,
    DISPUTE_OPENED,
    /** Verified, but nothing Payments acts on. */
    IGNORED
}
