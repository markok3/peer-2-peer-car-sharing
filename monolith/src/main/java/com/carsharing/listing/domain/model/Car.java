package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.Transmission;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Year;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Which car it is: make, model, model year, VIN and transmission ("Your car" step). A value object: changing any
 * detail replaces the whole Car. The rest of the car's description is {@link CarSpecs} ("Vehicle details" step).
 * Stored as embedded columns of {@code listing.listings}.
 *
 * @param vin optional; 17 characters, never I, O or Q (ISO 3779)
 */
@Embeddable
public record Car(
        String make,
        String model,
        @Column(name = "production_year") int year,
        String vin,
        @Enumerated(EnumType.STRING) Transmission transmission
) {

    private static final Pattern VIN = Pattern.compile("^[A-HJ-NPR-Z0-9]{17}$");

    public Car {
        make = Guard.notBlank(make, "make");
        model = Guard.notBlank(model, "model");
        vin = (Objects.isNull(vin) || vin.isBlank()) ? null : vin.strip().toUpperCase();
        Guard.notNull(transmission, "transmission");
        Guard.isTrue(year >= 1950 && year <= Year.now().getValue() + 1, "year is not plausible");
        Guard.isTrue(Objects.isNull(vin) || VIN.matcher(vin).matches(),
                "vin must have 17 letters and digits, without I, O and Q");
    }

    /** Whole years since the model year, counted from the given year (a car of the coming model year is 0). */
    public int ageIn(int currentYear) {
        return Math.max(0, currentYear - year);
    }
}
