package com.carsharing.booking.domain.enums;

/** Why a request was declined. */
public enum DeclineReason {
    /** The host said no. */
    DECLINED_BY_HOST,
    /** The host accepted another request for some of the same days, or blocked them. */
    DATES_TAKEN,
    /** Our team terminated the renter's or the host's account, so the request can't go ahead. */
    ACCOUNT_RESTRICTED
}
