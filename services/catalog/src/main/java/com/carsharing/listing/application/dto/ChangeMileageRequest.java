package com.carsharing.listing.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;

/**
 * Extra mileage v1: how many kilometres a day the car includes and what each extra kilometre costs.
 *
 * @param dailyMileageLimit {@code null} for unlimited kilometres (then {@code extraKmFee} is {@code null} too)
 * @param extraKmFee        required with a limit: from 0.05 to 5.00 in the car's currency
 */
public record ChangeMileageRequest(@Positive @Max(2000) Integer dailyMileageLimit, @Valid MoneyDto extraKmFee) {
}
