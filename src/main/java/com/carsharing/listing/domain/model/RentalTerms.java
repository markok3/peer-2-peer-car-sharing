package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.util.Objects;

/**
 * The host's rules for renting the car.
 *
 * @param dailyMileageLimit kilometres per day, or {@code null} for unlimited
 */
@Embeddable
public record RentalTerms(
        int minAge,
        int minLicenseYears,
        Integer dailyMileageLimit,
        boolean smokingAllowed,
        boolean petsAllowed
) {

    public RentalTerms {
        Guard.isTrue(minAge >= 18 && minAge <= 99, "minAge must be between 18 and 99");
        Guard.isTrue(minLicenseYears >= 0 && minLicenseYears <= 50, "minLicenseYears must be between 0 and 50");
        Guard.isTrue(Objects.isNull(dailyMileageLimit) || dailyMileageLimit > 0, "dailyMileageLimit must be positive");
    }

    public static RentalTerms standard() {
        return new RentalTerms(21, 1, null, false, false);
    }
}
