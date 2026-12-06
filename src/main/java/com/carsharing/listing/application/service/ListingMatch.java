package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.model.Listing;

/**
 * A search hit: the listing and how far it is from the searched point.
 */
public record ListingMatch(Listing listing, double distanceKm) {
}
