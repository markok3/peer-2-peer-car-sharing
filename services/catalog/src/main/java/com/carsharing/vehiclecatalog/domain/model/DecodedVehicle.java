package com.carsharing.vehiclecatalog.domain.model;

import java.util.Objects;

/**
 * What a VIN tells about a car. Every field may be {@code null} when the source does not know it.
 *
 * @param source where the answer came from: {@code VPIC} or {@code WMI} (the make only, from the manufacturer code)
 */
public record DecodedVehicle(
        String make,
        String model,
        Integer year,
        String bodyClass,
        String fuelType,
        String transmission,
        Integer doors,
        Integer seats,
        String source
) {

    public static DecodedVehicle makeOnly(String make) {
        return new DecodedVehicle(make, null, null, null, null, null, null, null, "WMI");
    }

    public boolean hasMake() {
        return Objects.nonNull(make) && !make.isBlank();
    }
}
