package com.carsharing.balances.domain.enums;

/**
 * Where a host's earning is: {@code PENDING_TRIP → IN_DISPUTE_WINDOW → AVAILABLE → PAID_OUT}, or {@code REVERSED}
 * when everything was refunded.
 */
public enum EarningStatus {
    /** The renter was charged; the trip has not ended (or been cancelled) yet. */
    PENDING_TRIP,
    /** The trip ended or was cancelled; released after the dispute window ({@code releaseOn}). */
    IN_DISPUTE_WINDOW,
    /** Released: part of the host's available balance. */
    AVAILABLE,
    /** Sent to the host (slice 5). */
    PAID_OUT,
    /** Everything was refunded to the renter: the host earns nothing from this trip. */
    REVERSED;

    /** Its money is in the host's available balance (or was sent from it). */
    public boolean isReleased() {
        return this == AVAILABLE || this == PAID_OUT;
    }
}
