package com.carsharing.support.domain.enums;

/**
 * A booking's status as Booking published it, in Booking's own words (migration step 7, D4). Only moves forward:
 * requested, confirmed, in progress, then one of the final ones; a final status never changes.
 */
public enum KnownTripStatus {
    REQUESTED(0),
    CONFIRMED(1),
    IN_PROGRESS(2),
    COMPLETED(3),
    CANCELLED(3),
    DECLINED(3),
    EXPIRED(3);

    private final int stage;

    KnownTripStatus(int stage) {
        this.stage = stage;
    }

    /** {@code next} comes later in a booking's life than this status. */
    public boolean isBefore(KnownTripStatus next) {
        return stage < 3 && next.stage > stage;
    }
}
