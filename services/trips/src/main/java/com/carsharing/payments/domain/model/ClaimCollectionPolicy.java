package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import java.time.Duration;
import java.time.Instant;

/**
 * How an unpaid damage claim is collected (claims v3, {@code docs/claims/damage-claims-v3-unpaid-claims-collection.md}),
 * counted from when the charge became payable: a reminder, then overdue (no more bookings, and the saved card is
 * charged when the renter agreed to it at checkout), more automatic tries, our team's attention, and finally the
 * platform paying the host itself.
 *
 * @param termsVersion    the version of the checkout terms the renter agrees to ({@link TripPayment#acceptClaimTerms})
 * @param remindAfter     when the renter is reminded to pay
 * @param overdueAfter    when the claim is overdue: no bookings, first automatic charge
 * @param retryAfter      how long after a failed automatic charge the next one is tried
 * @param maxAutoAttempts how many automatic charges are tried at most
 * @param escalateAfter   when our team is asked to consider suspending the renter
 * @param coverAfter      when the platform pays the host from its protection fund
 */
public record ClaimCollectionPolicy(int termsVersion, Duration remindAfter, Duration overdueAfter,
                                    Duration retryAfter, int maxAutoAttempts, Duration escalateAfter,
                                    Duration coverAfter) {

    /** V1 (2026-12-08): reminder on day 5, overdue and charged on day 7, 3 tries 3 days apart, team on 14, cover on 30. */
    public static final ClaimCollectionPolicy V1 = new ClaimCollectionPolicy(1, Duration.ofDays(5), Duration.ofDays(7),
            Duration.ofDays(3), 3, Duration.ofDays(14), Duration.ofDays(30));

    /**
     * V2 (2026-12-08, security deposit v1): the same times; the checkout terms also let us renew the trip's security
     * deposit hold on the renter's card without them and use it toward damage they accept or our team approves.
     */
    public static final ClaimCollectionPolicy V2 = new ClaimCollectionPolicy(2, V1.remindAfter(), V1.overdueAfter(),
            V1.retryAfter(), V1.maxAutoAttempts(), V1.escalateAfter(), V1.coverAfter());

    /**
     * V3 (2026-12-09, extra mileage v1): the same times; the checkout terms also let us charge the kilometres a trip
     * goes over its allowance to the renter's card at check-out.
     */
    public static final ClaimCollectionPolicy V3 = new ClaimCollectionPolicy(3, V1.remindAfter(), V1.overdueAfter(),
            V1.retryAfter(), V1.maxAutoAttempts(), V1.escalateAfter(), V1.coverAfter());

    /** The first terms version that covers charges for extra kilometres. */
    public static final int MILEAGE_TERMS_VERSION = 3;

    /** The first terms version that covers the security deposit. */
    public static final int DEPOSIT_TERMS_VERSION = 2;

    public ClaimCollectionPolicy {
        Guard.isTrue(termsVersion > 0, "termsVersion must be positive");
        Guard.notNull(remindAfter, "remindAfter");
        Guard.notNull(overdueAfter, "overdueAfter");
        Guard.notNull(retryAfter, "retryAfter");
        Guard.notNull(escalateAfter, "escalateAfter");
        Guard.notNull(coverAfter, "coverAfter");
        Guard.isTrue(remindAfter.compareTo(overdueAfter) < 0, "the reminder comes before the claim is overdue");
        Guard.isTrue(overdueAfter.compareTo(escalateAfter) <= 0, "escalation comes after the claim is overdue");
        Guard.isTrue(escalateAfter.compareTo(coverAfter) <= 0, "the platform covers after escalating");
        Guard.isTrue(maxAutoAttempts >= 0, "maxAutoAttempts can't be negative");
        Guard.isTrue(retryAfter.isPositive(), "retryAfter must be positive");
    }

    public Instant remindAt(Instant dueSince) {
        return dueSince.plus(remindAfter);
    }

    /** The day the renter must pay by: after it, the claim is overdue. */
    public Instant payBy(Instant dueSince) {
        return dueSince.plus(overdueAfter);
    }

    public Instant escalateAt(Instant dueSince) {
        return dueSince.plus(escalateAfter);
    }

    public Instant coverAt(Instant dueSince) {
        return dueSince.plus(coverAfter);
    }
}
