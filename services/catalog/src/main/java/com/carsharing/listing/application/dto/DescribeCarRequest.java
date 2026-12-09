package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.OdometerRange;
import com.carsharing.listing.domain.enums.Transmission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Step "Your car". Make, model and year are usually prefilled from the vehicle catalog (VIN decoding) and may be
 * changed by the host.
 *
 * @param vin        optional, 17 characters
 * @param cleanTitle the car was never declared a total loss
 */
public record DescribeCarRequest(
        @NotNull @Valid LocationDto location,
        @Pattern(regexp = "^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$", message = "must be 17 letters and digits without I, O, Q")
        String vin,
        @NotBlank @Size(max = 50) String make,
        @NotBlank @Size(max = 50) String model,
        @NotNull Integer year,
        @NotNull Transmission transmission,
        @NotNull OdometerRange odometer,
        @NotNull Boolean cleanTitle
) {
}
