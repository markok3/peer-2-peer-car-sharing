package com.carsharing.hosts.domain.enums;

public enum HostStatus {

    /** Registered, but no payout account or accepted agreement yet: cannot list cars. */
    ONBOARDING,

    /** May list cars. */
    ACTIVE,

    /** Blocked by staff. */
    SUSPENDED,

    /** Closed by the host. Final. */
    CLOSED
}
