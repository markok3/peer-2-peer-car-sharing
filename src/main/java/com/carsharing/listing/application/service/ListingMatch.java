package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.enums.Airport;
import com.carsharing.listing.domain.model.Listing;

/**
 * A search hit: the listing and how far it is from the searched point.
 *
 * @param airport an airport in the searched area the host hands the car over at, or {@code null}; for a car whose
 *                own area is outside the search, {@code distanceKm} is the airport's distance
 */
public record ListingMatch(Listing listing, double distanceKm, Airport airport) {
}
