package com.carsharing.booking.domain.enums;

/**
 * Why a confirmed booking was cancelled. The host always gives one; the renter may; our team always does and may also
 * use the reasons only it gives ({@link #onlyForSupport()}, support v6).
 */
public enum CancellationReason {
    /** The host needs the car on these days (they blocked them, they use it themselves). */
    CAR_UNAVAILABLE,
    /** The car needs a repair or a service. */
    CAR_NEEDS_REPAIR,
    /** Something came up for the host or the renter. */
    PERSONAL_REASONS,
    /** The renter's plans changed. */
    PLANS_CHANGED,
    OTHER,
    /** Our team: the car or the trip may not be safe. */
    SAFETY_CONCERN,
    /** Our team removed the car from the platform. */
    LISTING_REMOVED,
    /** Our team suspended or closed the renter's or the host's account. */
    ACCOUNT_RESTRICTED,
    /** The host took the car off the platform (car removal v1): set by Booking itself, never picked. */
    CAR_DELISTED;

    /** Reasons only our team gives; a renter or a host can't pick them. */
    public boolean onlyForSupport() {
        return this == SAFETY_CONCERN || this == LISTING_REMOVED || this == ACCOUNT_RESTRICTED;
    }

    /** Whether a renter or a host may pick this reason when they cancel themselves. */
    public boolean pickableByRenterOrHost() {
        return !onlyForSupport() && this != CAR_DELISTED;
    }
}
