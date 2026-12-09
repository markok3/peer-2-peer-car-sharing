package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;

/**
 * How far a renter may drive the car (extra mileage v1): {@code dailyLimitKm} kilometres for each trip day, and
 * {@code extraKmFee} for every kilometre over that. Booking's copy of the host's choice (Listing's events); each
 * booking copies it when placed, so the trip keeps the terms the renter booked with. A car with unlimited kilometres
 * has none ({@code null}).
 */
@Embeddable
public record MileageTerms(Integer dailyLimitKm, @Embedded Money extraKmFee) {

    public MileageTerms {
        Guard.notNull(dailyLimitKm, "dailyLimitKm");
        Guard.isTrue(dailyLimitKm > 0, "dailyLimitKm must be positive");
        Guard.notNull(extraKmFee, "extraKmFee");
        Guard.isTrue(extraKmFee.isPositive(), "extraKmFee must be positive");
    }

    /**
     * The terms Listing sent, or {@code null} for unlimited kilometres (also for events from before extra mileage v1,
     * and for a limit without a fee, which can't be charged).
     */
    public static MileageTerms ofOrUnlimited(Integer dailyLimitKm, Money extraKmFee) {
        if (dailyLimitKm == null || dailyLimitKm <= 0 || extraKmFee == null || !extraKmFee.isPositive()) {
            return null;
        }
        return new MileageTerms(dailyLimitKm, extraKmFee);
    }

    /** The kilometres a trip of {@code days} days includes. */
    public int includedKmFor(long days) {
        return Math.toIntExact(dailyLimitKm * Math.max(1, days));
    }

    /** What {@code extraKm} kilometres over the allowance cost. */
    public Money chargeFor(int extraKm) {
        return extraKmFee.times(extraKm);
    }
}
