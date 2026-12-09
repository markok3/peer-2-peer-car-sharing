package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.Embeddable;
import java.util.Objects;
import java.util.Set;

/**
 * The host brings the car to the renter's address and collects it there (delivery v1): within {@code radiusKm} of
 * the car's pick-up spot, in a straight line, for {@code baseFee} plus {@code feePerKm} for every started kilometre,
 * or free for trips of {@code freeFromDays} days or more. One fee covers bringing and collecting.
 *
 * @param baseFee      zero means free delivery
 * @param feePerKm     {@code null} for none
 * @param freeFromDays 2, 3, 5, 7 or 14 days, or {@code null}
 */
@Embeddable
public record DeliveryOffer(Integer radiusKm, Money baseFee, Money feePerKm, Integer freeFromDays) {

    public static final int MAX_RADIUS_KM = 50;
    public static final Set<Integer> FREE_FROM_DAYS = Set.of(2, 3, 5, 7, 14);

    public DeliveryOffer {
        Guard.notNull(radiusKm, "radiusKm");
        Guard.isTrue(radiusKm >= 1 && radiusKm <= MAX_RADIUS_KM,
                "the delivery radius must be between 1 and " + MAX_RADIUS_KM + " km");
        Guard.notNull(baseFee, "baseFee");
        if (Objects.nonNull(feePerKm)) {
            Guard.isTrue(feePerKm.currency().equals(baseFee.currency()), "delivery fees must be in one currency");
            feePerKm = feePerKm.isPositive() ? feePerKm : null;
        }
        Guard.isTrue(Objects.isNull(freeFromDays) || FREE_FROM_DAYS.contains(freeFromDays),
                "free delivery can start from 2, 3, 5, 7 or 14 days");
    }

    /** Whether a point this far from the car's pick-up spot is inside the delivery radius. */
    public boolean covers(double distanceKm) {
        return distanceKm <= radiusKm;
    }

    /** Base fee plus the fee per kilometre for this many whole kilometres (the trip's length aside). */
    public Money feeFor(int chargedKm) {
        return Objects.isNull(feePerKm) ? baseFee : baseFee.plus(feePerKm.times(chargedKm));
    }

    /** Whole kilometres charged for a distance: rounded up, at least one (Booking charges the same). */
    public static int chargedKm(double distanceKm) {
        return (int) Math.max(1, Math.ceil(distanceKm));
    }

    public String currency() {
        return baseFee.currency();
    }
}
