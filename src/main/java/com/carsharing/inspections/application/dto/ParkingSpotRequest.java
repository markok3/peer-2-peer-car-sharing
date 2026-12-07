package com.carsharing.inspections.application.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Delivery v1, check-out of a delivered trip: where the renter left the car.
 *
 * @param imageId a photo of the spot (the renter's upload); required when the car was handed over at an airport
 */
public record ParkingSpotRequest(
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @Size(max = 500) String note,
        UUID imageId
) {
}
