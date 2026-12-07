package com.carsharing.inspections.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The dashboard photo and what it shows.
 *
 * @param fuelLevelEighths eighths of a tank: 0 empty, 4 half, 8 full
 */
public record RecordDashboardRequest(
        @NotNull UUID imageId,
        @NotNull @Min(0) @Max(2_000_000) Integer odometerKm,
        @NotNull @Min(0) @Max(8) Integer fuelLevelEighths
) {
}
