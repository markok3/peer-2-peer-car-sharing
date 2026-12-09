package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.Embeddable;
import java.util.Objects;

/**
 * Booking's copy of the host's delivery to addresses (delivery v1, from Listing's events): within {@code radiusKm} of
 * the car's pick-up spot, for the base fee plus the fee per started kilometre, or free for trips of
 * {@code freeFromDays} days or more. One fee covers bringing the car and collecting it.
 *
 * @param feePerKm     {@code null} for none
 * @param freeFromDays {@code null} for never
 */
@Embeddable
public record DeliveryTerms(Integer radiusKm, Money baseFee, Money feePerKm, Integer freeFromDays) {

    public DeliveryTerms {
        Guard.notNull(radiusKm, "radiusKm");
        Guard.notNull(baseFee, "baseFee");
    }

    public boolean covers(double distanceKm) {
        return distanceKm <= radiusKm;
    }

    /**
     * What delivering this far costs for a trip of this period.
     *
     * @param chargedKm whole kilometres, rounded up
     */
    public Money feeFor(int chargedKm, DateRange period) {
        if (Objects.nonNull(freeFromDays) && period.days() >= freeFromDays) {
            return Money.of(java.math.BigDecimal.ZERO, baseFee.currency());
        }
        return Objects.isNull(feePerKm) ? baseFee : baseFee.plus(feePerKm.times(chargedKm));
    }
}
