package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.model.BodyType;
import com.carsharing.listing.domain.model.FuelType;
import com.carsharing.listing.domain.model.Transmission;
import java.math.BigDecimal;

/**
 * Filters for searching active listings. A {@code null} filter is ignored.
 */
public record ListingSearchCriteria(
        double minLatitude,
        double maxLatitude,
        double minLongitude,
        double maxLongitude,
        BodyType bodyType,
        Transmission transmission,
        FuelType fuelType,
        Integer minSeats,
        BigDecimal maxDailyPrice
) {
}
