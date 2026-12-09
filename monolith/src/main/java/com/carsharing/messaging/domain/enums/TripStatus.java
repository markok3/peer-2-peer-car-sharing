package com.carsharing.messaging.domain.enums;

/** Messaging's copy of where a booking between the two participants stands, kept from Booking's events. */
public enum TripStatus {
    REQUESTED,
    CONFIRMED,
    DECLINED,
    EXPIRED,
    CANCELLED,
    IN_PROGRESS,
    COMPLETED
}
