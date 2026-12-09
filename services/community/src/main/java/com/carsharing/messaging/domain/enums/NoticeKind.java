package com.carsharing.messaging.domain.enums;

/** What a system notice tells the participants about a booking between them. */
public enum NoticeKind {
    BOOKING_REQUESTED,
    BOOKING_CONFIRMED,
    BOOKING_DECLINED,
    BOOKING_REQUEST_EXPIRED,
    BOOKING_CANCELLED,
    TRIP_STARTED,
    TRIP_COMPLETED,
    EARLY_RETURN_REQUESTED,
    EARLY_RETURN_ACCEPTED,
    EARLY_RETURN_DECLINED,
    EARLY_RETURN_WITHDRAWN,
    EARLY_RETURN_COMPLETED,
    EARLY_RETURN_MISSED
}
