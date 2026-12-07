package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import com.carsharing.listing.domain.enums.Transmission;
import com.carsharing.listing.domain.model.SearchArea;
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

    /**
     * The bounding box of the search area, with the optional filters.
     */
    public static ListingSearchCriteria within(SearchArea area, BodyType bodyType, Transmission transmission,
                                               FuelType fuelType, Integer minSeats, BigDecimal maxDailyPrice) {
        return new ListingSearchCriteria(area.minLatitude(), area.maxLatitude(), area.minLongitude(),
                area.maxLongitude(), bodyType, transmission, fuelType, minSeats, maxDailyPrice);
    }
}
