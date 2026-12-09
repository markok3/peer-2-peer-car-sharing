package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.Feature;
import com.carsharing.listing.domain.enums.FuelType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** Step "Vehicle details". */
public record DescribeVehicleRequest(
        @NotBlank @Size(max = 15) String plate,
        @NotNull BodyType bodyType,
        @NotNull FuelType fuelType,
        @Min(1) @Max(9) int seats,
        @Min(2) @Max(6) int doors,
        Set<Feature> features,
        @Size(max = 2000) String description
) {
}
