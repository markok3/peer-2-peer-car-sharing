package com.carsharing.balances.domain.enums;

/** Where a host's earning comes from (claims v2). */
public enum EarningKind {
    /** The host's share of a trip the renter paid for. */
    TRIP,
    /** What a renter paid for a damage claim: all of it is the host's. */
    CLAIM,
    /** The part of a renter's security deposit that paid a damage claim (security deposit v1): all of it is the host's. */
    DEPOSIT,
    /**
     * What a renter paid for a trip's extra kilometres (extra mileage v1): the host's like the trip's price, less the
     * same platform fee.
     */
    MILEAGE
}
