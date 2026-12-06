package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.AdvanceNotice;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * When the car can be booked ("Car availability" step): how much notice the host needs and how short and how long
 * a trip may be.
 */
@Embeddable
public record Availability(
        @Enumerated(EnumType.STRING) AdvanceNotice advanceNotice,
        int minTripDays,
        int maxTripDays
) {

    public static final int LONGEST_TRIP_DAYS = 90;

    public Availability {
        Guard.notNull(advanceNotice, "advanceNotice");
        Guard.isTrue(minTripDays >= 1 && minTripDays <= 30, "minTripDays must be between 1 and 30");
        Guard.isTrue(maxTripDays >= 1 && maxTripDays <= LONGEST_TRIP_DAYS,
                "maxTripDays must be between 1 and " + LONGEST_TRIP_DAYS);
        Guard.isTrue(minTripDays <= maxTripDays, "the shortest trip cannot be longer than the longest trip");
    }

    /** One day's notice, trips of 1 to 30 days. */
    public static Availability standard() {
        return new Availability(AdvanceNotice.ONE_DAY, 1, 30);
    }
}
