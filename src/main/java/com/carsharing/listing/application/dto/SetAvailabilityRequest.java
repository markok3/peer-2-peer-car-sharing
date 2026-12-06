package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.AdvanceNotice;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Step "Car availability", with the daily price. */
public record SetAvailabilityRequest(
        @NotNull AdvanceNotice advanceNotice,
        @Min(1) @Max(30) int minTripDays,
        @Min(1) @Max(90) int maxTripDays,
        @NotNull @Valid MoneyDto dailyPrice
) {
}
