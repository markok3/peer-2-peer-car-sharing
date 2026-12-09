package com.carsharing.listing.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Delivery to the renter's address.
 *
 * @param radiusKm     1 to 50 km from the car's pick-up spot, straight line
 * @param baseFee      0 for free delivery
 * @param feePerKm     per started kilometre; {@code null} or 0 for none
 * @param freeFromDays free for trips of 2, 3, 5, 7 or 14 days or more; {@code null} for never
 */
public record DeliveryOfferDto(
        @NotNull @Min(1) @Max(50) Integer radiusKm,
        @NotNull @Valid FeeDto baseFee,
        @Valid FeeDto feePerKm,
        Integer freeFromDays
) {
}
