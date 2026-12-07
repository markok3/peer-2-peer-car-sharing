package com.carsharing.inspections.domain.enums;

/** Where a trip is, as far as inspecting the car goes. Translated from Booking's statuses. */
public enum TripStatus {
    /** Not confirmed (yet), or never happening: requested, declined, expired, cancelled. Nothing to inspect. */
    NOT_CONFIRMED,
    /** Confirmed, not started: the check-in can be done from the pick-up day. */
    UPCOMING,
    /** Started: the check-out can be done from the return day. */
    UNDER_WAY,
    /** Completed. */
    ENDED
}
