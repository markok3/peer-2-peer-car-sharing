package com.carsharing.payments.domain.enums;

/**
 * Where the renter's payment of a damage claim is (claims v2):
 * {@code DUE → PAYING (→ ACTION_REQUIRED | PROCESSING) → PAID}; a refused or abandoned attempt goes back to
 * {@code DUE}.
 */
public enum ClaimChargeStatus {
    /** The renter owes the amount and hasn't paid yet (or the last attempt was refused). */
    DUE,
    /** An attempt was stored and the provider is being asked to charge the card. */
    PAYING,
    /** The bank wants the renter to confirm (3-D Secure) before it charges the card. */
    ACTION_REQUIRED,
    /** The provider is still settling the payment; it tells us when it is done. */
    PROCESSING,
    /** Paid: the money is ours at the provider and the host's in their balance. */
    PAID;

    /** The renter may start paying now. */
    public boolean acceptsPayment() {
        return this == DUE || this == ACTION_REQUIRED;
    }
}
