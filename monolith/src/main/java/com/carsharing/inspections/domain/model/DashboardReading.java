package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * What the dashboard shows, as the renter read it next to the dashboard photo.
 *
 * @param odometerKm       the odometer, in km
 * @param fuelLevelEighths the fuel level in eighths of a tank: 0 empty, 4 half, 8 full
 */
@Embeddable
public record DashboardReading(
        @Column(name = "odometer_km") Integer odometerKm,
        @Column(name = "fuel_level_eighths") Integer fuelLevelEighths
) {

    public static final int MAX_ODOMETER_KM = 2_000_000;
    public static final int FULL_TANK = 8;

    public DashboardReading {
        Guard.notNull(odometerKm, "odometerKm");
        Guard.notNull(fuelLevelEighths, "fuelLevelEighths");
        Guard.isTrue(odometerKm >= 0 && odometerKm <= MAX_ODOMETER_KM,
                "the odometer reading must be between 0 and " + MAX_ODOMETER_KM + " km");
        Guard.isTrue(fuelLevelEighths >= 0 && fuelLevelEighths <= FULL_TANK,
                "the fuel level must be between empty (0) and full (" + FULL_TANK + ")");
    }
}
