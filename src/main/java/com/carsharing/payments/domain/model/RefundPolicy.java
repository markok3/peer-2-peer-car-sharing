package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.enums.CancellingSide;
import com.carsharing.shared.domain.Guard;
import java.time.Duration;
import java.time.Instant;

/**
 * Value object: how much of a charged trip is paid back when the booking is cancelled (payments plan v1, section 4).
 * Versioned: each trip payment keeps the version it was made under, so changing the policy never changes old trips.
 * <ul>
 *   <li>The host or our team (support v6) cancels: everything is paid back, always.</li>
 *   <li>The renter cancels at least {@code fullRefundBeforePickUp} before the pick-up day starts, or within
 *       {@code gracePeriod} of being charged: everything is paid back.</li>
 *   <li>The renter cancels later: everything except the first day's price. A delivery fee (delivery v1) is no day's
 *       price: a cancelled trip was never delivered, so it is always paid back.</li>
 * </ul>
 *
 * @param fullRefundBeforePickUp how long before the start of the pick-up day a renter still gets everything back
 * @param gracePeriod            how long after being charged a renter may change their mind for free
 */
public record RefundPolicy(int version, Duration fullRefundBeforePickUp, Duration gracePeriod) {

    /** The policy since payments plan v3, slice 3. */
    public static final RefundPolicy V1 = new RefundPolicy(1, Duration.ofHours(24), Duration.ofHours(1));

    public static final RefundPolicy CURRENT = V1;

    public RefundPolicy {
        Guard.isTrue(version > 0, "version must be positive");
        Guard.notNull(fullRefundBeforePickUp, "fullRefundBeforePickUp");
        Guard.notNull(gracePeriod, "gracePeriod");
    }

    public static RefundPolicy version(int version) {
        if (version == V1.version()) {
            return V1;
        }
        throw new IllegalArgumentException("Unknown refund policy version " + version);
    }

    /**
     * @param charged        what the renter paid for the whole trip, in minor units
     * @param deliveryFee    the part of it that paid for delivery, in minor units (0 without delivery)
     * @param days           the trip's number of days
     * @param pickUpStarts   the start of the pick-up day, in the platform's time zone
     * @param chargedAt      when the renter was charged (the booking was confirmed)
     * @param cancelledAt    when the booking was cancelled
     * @return how much is paid back, in minor units
     */
    public long refundFor(CancellingSide side, long charged, long deliveryFee, long days, Instant pickUpStarts,
                          Instant chargedAt, Instant cancelledAt) {
        Guard.isTrue(charged >= 0, "charged must not be negative");
        Guard.isTrue(deliveryFee >= 0 && deliveryFee <= charged, "the delivery fee must be part of what was charged");
        Guard.isTrue(days > 0, "days must be positive");
        if (side == CancellingSide.HOST || side == CancellingSide.SUPPORT) {
            return charged;
        }
        boolean earlyEnough = !cancelledAt.isAfter(pickUpStarts.minus(fullRefundBeforePickUp));
        boolean changedMindQuickly = cancelledAt.isBefore(chargedAt.plus(gracePeriod));
        if (earlyEnough || changedMindQuickly) {
            return charged;
        }
        long firstDay = (charged - deliveryFee) / days;
        return charged - firstDay;
    }
}
