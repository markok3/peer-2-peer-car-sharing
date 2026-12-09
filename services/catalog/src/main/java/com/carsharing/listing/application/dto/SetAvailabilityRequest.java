package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.AdvanceNotice;
import com.carsharing.listing.domain.enums.BookingMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Step "Car availability", with the daily price and how renters book (instantly or by request).
 *
 * @param mileage extra mileage v1: the kilometres a day and the fee per extra km; {@code null} keeps the car's
 */
public record SetAvailabilityRequest(
        @NotNull AdvanceNotice advanceNotice,
        @Min(1) @Max(30) int minTripDays,
        @Min(1) @Max(90) int maxTripDays,
        @NotNull @Valid MoneyDto dailyPrice,
        @NotNull BookingMode bookingMode,
        @Valid ChangeMileageRequest mileage
) {
}
