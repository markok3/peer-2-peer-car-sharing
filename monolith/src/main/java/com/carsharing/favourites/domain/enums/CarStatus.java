package com.carsharing.favourites.domain.enums;

/**
 * Whether a car renters saved can still be rented, as Favourites last heard from Listing.
 */
public enum CarStatus {
    /** Live: in search and bookable. Only listed cars can be saved. */
    LISTED,
    /** Snoozed by the host for now; may come back. Stays in favourites, marked as not available right now. */
    PAUSED,
    /** Taken off the market by the host (or because the host account was closed). Stays in favourites, marked. */
    DELISTED
}
