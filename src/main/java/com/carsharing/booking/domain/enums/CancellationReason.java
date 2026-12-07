package com.carsharing.booking.domain.enums;

/** Why a confirmed booking was cancelled. The host always gives one; the renter may. */
public enum CancellationReason {
    /** The host needs the car on these days (they blocked them, they use it themselves). */
    CAR_UNAVAILABLE,
    /** The car needs a repair or a service. */
    CAR_NEEDS_REPAIR,
    /** Something came up for the host or the renter. */
    PERSONAL_REASONS,
    /** The renter's plans changed. */
    PLANS_CHANGED,
    OTHER
}
