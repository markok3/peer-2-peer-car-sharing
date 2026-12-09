package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Objects;
import java.util.Set;

/**
 * Query parameters of {@code GET /api/v1/listings/cities}: the cities with active listings that match the same
 * optional filters as browsing.
 */
public record ListingCitiesRequest(
        Set<BodyType> bodyTypes,
        Set<FuelType> fuelTypes,
        @Min(1) @Max(9) Integer minSeats,
        @Min(1) @Max(MAX_LIMIT) Integer limit
) {

    public static final int DEFAULT_LIMIT = 10;
    public static final int MAX_LIMIT = 100;

    public int limitOrDefault() {
        return Objects.requireNonNullElse(limit, DEFAULT_LIMIT);
    }
}
