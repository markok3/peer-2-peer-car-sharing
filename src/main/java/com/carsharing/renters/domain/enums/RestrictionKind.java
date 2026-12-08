package com.carsharing.renters.domain.enums;

/** How staff restricted a renter account (support v6). */
public enum RestrictionKind {

    /** The renter can't book until staff reinstate the account. */
    SUSPENSION,

    /** The account is removed from the platform; only an appeal can bring it back. */
    TERMINATION
}
