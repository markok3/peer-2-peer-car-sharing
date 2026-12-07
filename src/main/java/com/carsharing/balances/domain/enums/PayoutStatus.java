package com.carsharing.balances.domain.enums;

/**
 * Where a payout of one earning is: {@code REQUESTED → SENT}, or {@code FAILED} (tried again on the next run), or
 * {@code OFFSET} when the earning only paid back what the host owed (nothing to send).
 */
public enum PayoutStatus {
    /** About to be sent (or a crash interrupted sending: sent again with the same idempotency key). */
    REQUESTED,
    /** The provider took it: the money is in the host's payout account. */
    SENT,
    /** The provider refused it; tried again on the next run, up to {@code Payout.MAX_ATTEMPTS}. */
    FAILED,
    /** Nothing was sent: the earning only covered what the host owed. */
    OFFSET;

    public boolean isOpen() {
        return this == REQUESTED || this == FAILED;
    }
}
