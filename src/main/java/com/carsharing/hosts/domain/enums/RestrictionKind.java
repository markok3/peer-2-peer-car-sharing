package com.carsharing.hosts.domain.enums;

/** How staff restricted a host account (support v6). */
public enum RestrictionKind {

    /** The host's cars are taken off the platform and the host can't list until staff reinstate the account. */
    SUSPENSION,

    /** The account is removed from the platform; only an appeal can bring it back. */
    TERMINATION
}
