package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import java.time.Year;

/**
 * What the car is. A value object: changing any detail replaces the whole Car.
 */
public record Car(
        String make,
        String model,
        int year,
        String plate,
        String vin,
        BodyType bodyType,
        Transmission transmission,
        FuelType fuelType,
        int seats,
        int doors
) {

    public Car {
        make = Guard.notBlank(make, "make");
        model = Guard.notBlank(model, "model");
        plate = Guard.notBlank(plate, "plate").toUpperCase();
        vin = (vin == null || vin.isBlank()) ? null : vin.strip().toUpperCase();
        Guard.notNull(bodyType, "bodyType");
        Guard.notNull(transmission, "transmission");
        Guard.notNull(fuelType, "fuelType");
        Guard.isTrue(year >= 1950 && year <= Year.now().getValue() + 1, "year is not plausible");
        Guard.isTrue(seats >= 1 && seats <= 9, "seats must be between 1 and 9");
        Guard.isTrue(doors >= 2 && doors <= 6, "doors must be between 2 and 6");
        Guard.isTrue(vin == null || vin.length() == 17, "vin must have 17 characters");
    }
}
