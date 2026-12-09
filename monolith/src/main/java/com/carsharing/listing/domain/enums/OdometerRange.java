package com.carsharing.listing.domain.enums;

/**
 * The car's odometer reading, in kilometres, as a range (hosts rarely know the exact figure when listing).
 */
public enum OdometerRange {
    UNDER_50K,
    FROM_50K_TO_100K,
    FROM_100K_TO_150K,
    FROM_150K_TO_200K,
    OVER_200K
}
