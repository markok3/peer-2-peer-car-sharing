package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import com.carsharing.listing.domain.enums.ListingOrder;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import java.util.Set;

/**
 * Query parameters of {@code GET /api/v1/listings/browse}: active listings without a location, for example the
 * home page rows. Every filter is optional; {@code bodyTypes} and {@code fuelTypes} match any of their values
 * ({@code fuelTypes=ELECTRIC,HYBRID}).
 */
public record ListingBrowseRequest(
        @Size(max = 100) String city,
        Set<BodyType> bodyTypes,
        Set<FuelType> fuelTypes,
        @Min(1) @Max(9) Integer minSeats,
        ListingOrder sort,
        @Min(1) @Max(MAX_LIMIT) Integer limit
) {

    public static final int DEFAULT_LIMIT = 12;
    public static final int MAX_LIMIT = 50;

    public ListingOrder sortOrDefault() {
        return Objects.requireNonNullElse(sort, ListingOrder.NEWEST);
    }

    public int limitOrDefault() {
        return Objects.requireNonNullElse(limit, DEFAULT_LIMIT);
    }
}
