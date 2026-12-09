package com.carsharing.reviews.domain.enums;

/** The two sides of a trip; each reviews the other. */
public enum Party {
    /** Rented the car; reviews the car and its host. */
    RENTER,
    /** Owns the car; reviews the renter. */
    HOST
}
