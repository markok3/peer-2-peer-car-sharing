package com.carsharing.listing.application.dto;

/**
 * A city with active listings, and how many there are.
 */
public record ListingCityResponse(String city, long listingCount) {
}
