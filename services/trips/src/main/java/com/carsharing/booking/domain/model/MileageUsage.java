package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import java.util.Objects;

/**
 * How far a completed trip went (extra mileage v1): the odometer at pick-up and at return (the renter's check-in and
 * check-out readings), the kilometres driven, what the trip included and what it cost to drive over that. Recorded
 * once, when the trip ends; a car with unlimited kilometres has no allowance and no charge.
 *
 * @param includedKm  {@code null} for unlimited kilometres
 * @param extraCharge {@code null} when nothing is owed
 */
@Embeddable
public record MileageUsage(
        Integer pickUpOdometerKm,
        Integer returnOdometerKm,
        Integer drivenKm,
        Integer includedKm,
        Integer extraKm,
        @Embedded Money extraCharge
) {

    public MileageUsage {
        Guard.notNull(pickUpOdometerKm, "pickUpOdometerKm");
        Guard.notNull(returnOdometerKm, "returnOdometerKm");
        Guard.isTrue(returnOdometerKm >= pickUpOdometerKm, "the odometer can't go back during a trip");
        Guard.isTrue(Objects.equals(drivenKm, returnOdometerKm - pickUpOdometerKm), "drivenKm must match the readings");
        Guard.isTrue(Objects.nonNull(extraKm) && extraKm >= 0, "extraKm must not be negative");
    }

    /**
     * Works out a trip's mileage from the odometer readings: over the allowance of {@code terms} for {@code days}
     * trip days, every kilometre is charged at the terms' fee; with unlimited kilometres ({@code terms == null})
     * nothing is.
     */
    public static MileageUsage of(int pickUpOdometerKm, int returnOdometerKm, MileageTerms terms, long days) {
        int driven = returnOdometerKm - pickUpOdometerKm;
        if (Objects.isNull(terms)) {
            return new MileageUsage(pickUpOdometerKm, returnOdometerKm, driven, null, 0, null);
        }
        int included = terms.includedKmFor(days);
        int extra = Math.max(0, driven - included);
        return new MileageUsage(pickUpOdometerKm, returnOdometerKm, driven, included, extra,
                extra > 0 ? terms.chargeFor(extra) : null);
    }

    public boolean isCharged() {
        return Objects.nonNull(extraCharge) && extraCharge.isPositive();
    }
}
