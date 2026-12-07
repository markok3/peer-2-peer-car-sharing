package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import java.util.Set;

/**
 * Filters for browsing active listings without a location (home page rows). A {@code null} or empty filter is
 * ignored; a listing matches a set when it has any of its values.
 *
 * @param city compared without case and surrounding spaces
 */
public record ListingBrowseCriteria(
        String city,
        Set<BodyType> bodyTypes,
        Set<FuelType> fuelTypes,
        Integer minSeats
) {
}
