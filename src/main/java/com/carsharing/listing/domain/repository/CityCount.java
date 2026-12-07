package com.carsharing.listing.domain.repository;

/**
 * A city with active listings and how many there are. {@code city} is one spelling of it as hosts typed it; cities
 * are told apart without case and surrounding spaces.
 */
public record CityCount(String city, long listingCount) {
}
