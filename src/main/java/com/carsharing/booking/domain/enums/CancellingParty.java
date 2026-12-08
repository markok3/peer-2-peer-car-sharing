package com.carsharing.booking.domain.enums;

/** Who cancelled a booking. SUPPORT: our team (support v6); it counts against neither side. */
public enum CancellingParty {
    RENTER,
    HOST,
    SUPPORT
}
