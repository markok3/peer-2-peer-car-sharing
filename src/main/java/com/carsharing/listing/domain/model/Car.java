package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import com.carsharing.listing.domain.enums.Transmission;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Year;
import java.util.Objects;

/**
 * What the car is. A value object: changing any detail replaces the whole Car.
 * Stored as embedded columns of {@code listing.listings}.
 */
@Embeddable
public record Car(
        String make,
        String model,
        @Column(name = "production_year") int year,
        String plate,
        String vin,
        @Enumerated(EnumType.STRING) BodyType bodyType,
        @Enumerated(EnumType.STRING) Transmission transmission,
        @Enumerated(EnumType.STRING) FuelType fuelType,
        int seats,
        int doors
) {

    public Car {
        make = Guard.notBlank(make, "make");
        model = Guard.notBlank(model, "model");
        plate = Guard.notBlank(plate, "plate").toUpperCase();
        vin = (Objects.isNull(vin) || vin.isBlank()) ? null : vin.strip().toUpperCase();
        Guard.notNull(bodyType, "bodyType");
        Guard.notNull(transmission, "transmission");
        Guard.notNull(fuelType, "fuelType");
        Guard.isTrue(year >= 1950 && year <= Year.now().getValue() + 1, "year is not plausible");
        Guard.isTrue(seats >= 1 && seats <= 9, "seats must be between 1 and 9");
        Guard.isTrue(doors >= 2 && doors <= 6, "doors must be between 2 and 6");
        Guard.isTrue(Objects.isNull(vin) || vin.length() == 17, "vin must have 17 characters");
    }
}
