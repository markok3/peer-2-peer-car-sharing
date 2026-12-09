package com.carsharing.reviews.domain.enums;

/**
 * Where a booked trip stands, as far as Reviews needs to know (migration step 6, D4). Only moves forward:
 * {@code BOOKED} (requested or confirmed) to {@code CANCELLED} or {@code COMPLETED}; a completed trip stays completed.
 */
public enum TripCopyStatus {
    BOOKED,
    CANCELLED,
    COMPLETED
}
