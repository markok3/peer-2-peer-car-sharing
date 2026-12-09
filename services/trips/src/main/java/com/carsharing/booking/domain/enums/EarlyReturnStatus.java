package com.carsharing.booking.domain.enums;

/**
 * Where a renter's request to return the car early stands. Only {@code REQUESTED} is open: the host accepts it
 * ({@code ACCEPTED}: the car is due on the agreed day, nothing paid back yet) or declines it ({@code DECLINED}), the
 * renter withdraws it ({@code WITHDRAWN}), or its day passed (or the trip ended) before anyone answered
 * ({@code LAPSED}). An accepted one ends as {@code RETURNED} (the trip ended on the agreed day: the days are freed and
 * the refund sent) or {@code MISSED} (the agreed day passed with the trip still under way: no refund, the booked
 * return day stands).
 */
public enum EarlyReturnStatus {
    REQUESTED,
    ACCEPTED,
    DECLINED,
    WITHDRAWN,
    LAPSED,
    RETURNED,
    MISSED
}
