package com.carsharing.support.domain.enums;

import java.util.EnumSet;
import java.util.Set;

/** What a case is about, as the requester picks it. Payouts and listings are hosts' topics only. */
public enum CaseTopic {
    TRIP_PROBLEM,
    BOOKING,
    PAYMENTS,
    PAYOUTS,
    DAMAGE,
    ACCOUNT,
    LISTING,
    SAFETY,
    OTHER,
    /** The account appeals staff's suspension or termination (support v6). */
    APPEAL;

    private static final Set<CaseTopic> HOSTS_ONLY = EnumSet.of(PAYOUTS, LISTING);

    public boolean isFor(RequesterKind kind) {
        return kind == RequesterKind.HOST || !HOSTS_ONLY.contains(this);
    }
}
