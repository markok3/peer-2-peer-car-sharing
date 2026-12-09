package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * The host's rules for renting the car.
 * <p>
 * Mileage (extra mileage v1, {@code docs/payments/extra-mileage-v1-charge-and-dispute.md}): a car either has unlimited
 * kilometres (no limit, no fee) or includes {@code dailyMileageLimit} kilometres a day and charges
 * {@code extraKmFee} for each kilometre driven above what the trip includes. Booking copies both when a renter books.
 *
 * @param dailyMileageLimit kilometres per day, or {@code null} for unlimited
 * @param extraKmFee        what each kilometre over the trip's allowance costs; {@code null} exactly when unlimited
 */
@Embeddable
public record RentalTerms(
        int minAge,
        int minLicenseYears,
        Integer dailyMileageLimit,
        boolean smokingAllowed,
        boolean petsAllowed,
        Money extraKmFee
) {

    /** The most kilometres a day a host may include (more is as good as unlimited). */
    public static final int MAX_DAILY_MILEAGE_LIMIT = 2000;
    /** The smallest and largest fee per extra kilometre, in the car's currency. */
    public static final BigDecimal MIN_EXTRA_KM_FEE = new BigDecimal("0.05");
    public static final BigDecimal MAX_EXTRA_KM_FEE = new BigDecimal("5.00");

    public RentalTerms {
        Guard.isTrue(minAge >= 18 && minAge <= 99, "minAge must be between 18 and 99");
        Guard.isTrue(minLicenseYears >= 0 && minLicenseYears <= 50, "minLicenseYears must be between 0 and 50");
        Guard.isTrue(Objects.isNull(dailyMileageLimit)
                        || (dailyMileageLimit > 0 && dailyMileageLimit <= MAX_DAILY_MILEAGE_LIMIT),
                "dailyMileageLimit must be from 1 to %d km".formatted(MAX_DAILY_MILEAGE_LIMIT));
        if (Objects.isNull(dailyMileageLimit)) {
            Guard.isTrue(Objects.isNull(extraKmFee), "unlimited kilometres have no fee per extra km");
        } else {
            Guard.notNull(extraKmFee, "extraKmFee");
            Guard.isTrue(extraKmFee.amount().compareTo(MIN_EXTRA_KM_FEE) >= 0
                            && extraKmFee.amount().compareTo(MAX_EXTRA_KM_FEE) <= 0,
                    "the fee per extra km must be from %s to %s".formatted(MIN_EXTRA_KM_FEE, MAX_EXTRA_KM_FEE));
        }
    }

    public static RentalTerms standard() {
        return new RentalTerms(21, 1, null, false, false, null);
    }

    /** The same rules with another mileage: unlimited ({@code null}, {@code null}) or a daily limit and its fee. */
    public RentalTerms withMileage(Integer newDailyLimit, Money newExtraKmFee) {
        return new RentalTerms(minAge, minLicenseYears, newDailyLimit, smokingAllowed, petsAllowed, newExtraKmFee);
    }

    public boolean hasUnlimitedMileage() {
        return Objects.isNull(dailyMileageLimit);
    }
}
