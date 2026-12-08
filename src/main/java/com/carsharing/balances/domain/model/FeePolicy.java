package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;

/**
 * Value object: the platform's fee on a trip, from the host's share (payments plan v3, section 2). Versioned and
 * copied onto each earning, so changing it never changes old trips. {@code fee = floor(gross × bps / 10 000)}: the
 * rounding is in the host's favour, and gross = fee + net exactly. Refunds are split by the same rule.
 *
 * @param basisPoints 2000 = 20 %
 */
public record FeePolicy(int version, int basisPoints) {

    public static final FeePolicy V1 = new FeePolicy(1, 2000);

    public static final FeePolicy CURRENT = V1;

    /** Damage claims (claims v2): repair money is all the host's, the platform takes no fee. */
    public static final FeePolicy DAMAGE_CLAIMS = new FeePolicy(1, 0);

    public FeePolicy {
        Guard.isTrue(version > 0, "version must be positive");
        Guard.isTrue(basisPoints >= 0 && basisPoints <= 10_000, "basisPoints must be 0 to 10000");
    }

    public long feeOf(long grossMinor) {
        Guard.isTrue(grossMinor >= 0, "gross must not be negative");
        return Math.multiplyExact(grossMinor, basisPoints) / 10_000;
    }
}
