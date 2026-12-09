package com.carsharing.payments.domain.enums;

/** Where the charge for a trip's extra kilometres stands (extra mileage v1). */
public enum MileageChargeStatus {
    /** Owed and not paid: the automatic charge failed or wasn't allowed; the renter pays it on the trip's page. */
    DUE,
    /** An attempt was sent to the provider (automatic or by the renter); its answer isn't stored yet. */
    PAYING,
    /** The bank wants the renter to confirm the payment (3-D Secure). */
    ACTION_REQUIRED,
    /** The provider is still settling the payment. */
    PROCESSING,
    /** Charged. A dispute decided for the renter refunds part or all of it. */
    PAID,
    /** Our team decided the renter owes nothing, before it was paid. */
    WAIVED
}
