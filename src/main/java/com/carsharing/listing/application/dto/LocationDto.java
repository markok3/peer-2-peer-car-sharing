package com.carsharing.listing.application.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The car's pick-up spot as the host sets it: the pin on the map, the street address and city, and optional
 * instructions to find the car there (shown to renters only once a trip is confirmed).
 */
public record LocationDto(
        @DecimalMin("-90") @DecimalMax("90") double latitude,
        @DecimalMin("-180") @DecimalMax("180") double longitude,
        @NotBlank @Size(max = 255) String address,
        @NotBlank @Size(max = 100) String city,
        @Size(max = 500) String pickupInstructions
) {
}
