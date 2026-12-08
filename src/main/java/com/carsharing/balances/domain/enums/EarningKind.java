package com.carsharing.balances.domain.enums;

/** Where a host's earning comes from (claims v2). */
public enum EarningKind {
    /** The host's share of a trip the renter paid for. */
    TRIP,
    /** What a renter paid for a damage claim: all of it is the host's. */
    CLAIM
}
