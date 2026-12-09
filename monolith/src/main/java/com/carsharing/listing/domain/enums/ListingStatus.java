package com.carsharing.listing.domain.enums;

/**
 * Lifecycle of a listing: IN_PROGRESS → (publication) → SUBMITTED or ACTIVE ⇄ PAUSED, and DELISTED; REMOVED by our
 * team from any of them (support v6).
 */
public enum ListingStatus {
    /** The host is still going through the listing steps; resumable at its next open step. Not visible in search. */
    IN_PROGRESS,
    /** Every step is done, but the host account is not activated yet; goes live as soon as it is. */
    SUBMITTED,
    /** Visible in search and bookable. */
    ACTIVE,
    /** Snoozed by the host: hidden from search, no new bookings; existing bookings stay. Can be resumed. */
    PAUSED,
    /** Taken off the market (by the host, or because the host account was suspended or closed); can be relisted. */
    DELISTED,
    /** Removed by our team (support v6): not shown, and the host can't relist it until staff restore it. */
    REMOVED
}
