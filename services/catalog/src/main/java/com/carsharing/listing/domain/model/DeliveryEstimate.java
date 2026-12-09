package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Money;

/**
 * What delivery to a searched point costs before the trip dates are known (search results). Booking's quote at
 * checkout is the price; this is the same formula without the "free from N days" rule, which needs the dates.
 *
 * @param distanceKm   whole kilometres from the car's spot, rounded up (never more precise, so searches cannot pin
 *                     the spot down)
 * @param fee          base fee plus the fee per kilometre
 * @param freeFromDays delivery is free for trips of this many days or more; {@code null} for never
 */
public record DeliveryEstimate(int distanceKm, Money fee, Integer freeFromDays) {
}
