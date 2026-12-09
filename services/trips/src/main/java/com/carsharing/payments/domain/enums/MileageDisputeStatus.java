package com.carsharing.payments.domain.enums;

/** The renter's dispute of a mileage charge (extra mileage v1); the outcome follows from what they still owe. */
public enum MileageDisputeStatus {
    /** Waiting for our team. */
    OPEN,
    /** The renter owes all of it. */
    UPHELD,
    /** The renter owes part of it. */
    REDUCED,
    /** The renter owes nothing. */
    CANCELLED
}
