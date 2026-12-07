package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import com.carsharing.listing.domain.enums.Transmission;
import com.carsharing.shared.domain.DateRange;
import java.math.BigDecimal;

/**
 * What a renter is looking for. {@code period} and the filters are optional.
 *
 * @param deliveryOnly only cars delivered to the searched point or at an airport in the area
 */
public record ListingSearch(
        double latitude,
        double longitude,
        double radiusKm,
        DateRange period,
        BodyType bodyType,
        Transmission transmission,
        FuelType fuelType,
        Integer minSeats,
        BigDecimal maxDailyPrice,
        boolean deliveryOnly
) {
}
