package com.carsharing.listing.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

/**
 * {@code dailyMileageLimit} in kilometres; omit it for unlimited mileage.
 */
public record RentalTermsDto(
        @Min(18) @Max(99) int minAge,
        @Min(0) @Max(50) int minLicenseYears,
        @Positive Integer dailyMileageLimit,
        boolean smokingAllowed,
        boolean petsAllowed
) {
}
