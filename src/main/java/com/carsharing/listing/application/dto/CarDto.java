package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import com.carsharing.listing.domain.enums.Transmission;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CarDto(
        @NotBlank @Size(max = 50) String make,
        @NotBlank @Size(max = 50) String model,
        @Min(1950) int year,
        @NotBlank @Size(max = 15) String plate,
        @Size(min = 17, max = 17) String vin,
        @NotNull BodyType bodyType,
        @NotNull Transmission transmission,
        @NotNull FuelType fuelType,
        @Min(1) @Max(9) int seats,
        @Min(2) @Max(6) int doors
) {
}
