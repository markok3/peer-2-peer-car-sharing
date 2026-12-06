package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.model.BodyType;
import com.carsharing.listing.domain.model.FuelType;
import com.carsharing.listing.domain.model.Transmission;
import com.carsharing.shared.domain.DateRange;
import java.math.BigDecimal;

/**
 * What a renter is looking for. {@code period} and the filters are optional.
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
        BigDecimal maxDailyPrice
) {
}
