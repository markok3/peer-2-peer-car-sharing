package com.carsharing.listing.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

/**
 * {@code dailyMileageLimit} in kilometres; omit it (and {@code extraKmFee}) for unlimited mileage. With a limit,
 * {@code extraKmFee} is what each kilometre over the trip's allowance costs (extra mileage v1).
 */
public record RentalTermsDto(
        @Min(18) @Max(99) int minAge,
        @Min(0) @Max(50) int minLicenseYears,
        @Positive @Max(2000) Integer dailyMileageLimit,
        boolean smokingAllowed,
        boolean petsAllowed,
        @Valid MoneyDto extraKmFee
) {
}
