package com.carsharing.payments.domain.enums;

/**
 * Where a trip payment is. Moves only forward:
 * {@code AUTHORIZING → (ACTION_REQUIRED →) AUTHORIZED → CAPTURED}, or ends {@code VOIDED} or {@code FAILED}.
 * Refunds come in slice 3.
 */
public enum TripPaymentStatus {
    /** Stored, the provider is being asked to hold the amount on the card. */
    AUTHORIZING,
    /** The bank wants the renter to confirm (3-D Secure) before it holds the amount. */
    ACTION_REQUIRED,
    /** The amount is held on the renter's card and can be charged until the hold expires. */
    AUTHORIZED,
    /** The held amount was charged (the booking was confirmed). */
    CAPTURED,
    /** The hold was released without charging (declined, expired or cancelled booking, or never used). */
    VOIDED,
    /** The bank refused, the renter did not confirm, or charging failed. */
    FAILED;

    /** Still holds (or may still hold) money on the renter's card. */
    public boolean isOpen() {
        return this == AUTHORIZING || this == ACTION_REQUIRED || this == AUTHORIZED;
    }
}
