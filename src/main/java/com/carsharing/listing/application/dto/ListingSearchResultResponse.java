package com.carsharing.listing.application.dto;

/**
 * A public search hit: the listing as anyone may see it and how far it is from the searched point.
 */
public record ListingSearchResultResponse(PublicListingResponse listing, double distanceKm) {
}
