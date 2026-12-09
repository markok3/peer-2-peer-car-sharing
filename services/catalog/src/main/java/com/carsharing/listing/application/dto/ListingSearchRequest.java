package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import com.carsharing.listing.domain.enums.Transmission;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Query parameters of {@code GET /api/v1/listings/search}. Give both dates or neither. {@code delivery=true}
 * ("Deliver to me") keeps only cars the host would bring to the searched point, and cars handed over at an airport
 * in the area.
 */
public record ListingSearchRequest(
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @DecimalMin(value = "0", inclusive = false) @DecimalMax("200") Double radiusKm,
        LocalDate startDate,
        LocalDate endDate,
        BodyType bodyType,
        Transmission transmission,
        FuelType fuelType,
        @Min(1) @Max(9) Integer minSeats,
        @DecimalMin(value = "0", inclusive = false) BigDecimal maxDailyPrice,
        Boolean delivery
) {

    public static final double DEFAULT_RADIUS_KM = 10;

    public double radiusKmOrDefault() {
        return Objects.requireNonNullElse(radiusKm, DEFAULT_RADIUS_KM);
    }

    /** Input check (400): a search period needs both its dates, or none for a search without dates. */
    @AssertTrue(message = "Give both startDate and endDate, or neither")
    public boolean isBothDatesOrNeither() {
        return Objects.isNull(startDate) == Objects.isNull(endDate);
    }
}
