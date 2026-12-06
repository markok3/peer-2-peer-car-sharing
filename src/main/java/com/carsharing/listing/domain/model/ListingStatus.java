package com.carsharing.listing.domain.model;

public enum ListingStatus {
    /** Being prepared by the host; not visible in search. */
    DRAFT,
    /** Visible in search and bookable. */
    ACTIVE,
    /** Taken off the market by the host; can be published again. */
    DELISTED
}
