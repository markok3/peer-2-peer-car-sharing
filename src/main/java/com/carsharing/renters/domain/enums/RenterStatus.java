package com.carsharing.renters.domain.enums;

public enum RenterStatus {

    ACTIVE,

    /** Blocked by staff. */
    SUSPENDED,

    /** Closed by the renter. Final. */
    CLOSED
}
