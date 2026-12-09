package com.carsharing.listing.domain.enums;

/**
 * How browsed listings are ordered.
 */
public enum ListingOrder {
    /** Most recently added first. */
    NEWEST,
    /** Cheapest daily price first, then most recently added. */
    LOWEST_PRICE
}
