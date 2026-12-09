package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * The car's details a renter filters by ("Vehicle details" step): licence plate, body type, fuel, seats and doors.
 * Stored as embedded columns of {@code listing.listings}.
 */
@Embeddable
public record CarSpecs(
        String plate,
        @Enumerated(EnumType.STRING) BodyType bodyType,
        @Enumerated(EnumType.STRING) FuelType fuelType,
        int seats,
        int doors
) {

    public CarSpecs {
        plate = Guard.notBlank(plate, "plate").toUpperCase();
        Guard.isTrue(plate.length() <= 15, "plate must be at most 15 characters");
        Guard.notNull(bodyType, "bodyType");
        Guard.notNull(fuelType, "fuelType");
        Guard.isTrue(seats >= 1 && seats <= 9, "seats must be between 1 and 9");
        Guard.isTrue(doors >= 2 && doors <= 6, "doors must be between 2 and 6");
    }
}
