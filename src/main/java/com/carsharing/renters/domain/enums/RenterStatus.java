package com.carsharing.renters.domain.enums;

public enum RenterStatus {

    ACTIVE,

    /** Blocked by staff. */
    SUSPENDED,

    /** Closed by the renter. Final. */
    CLOSED,

    /** Removed by staff (support v6); an appeal can reinstate it. */
    TERMINATED
}
