package com.carsharing.booking.domain.enums;

/**
 * Where a renter's request to return the car early stands. Only {@code REQUESTED} is open: the host accepts it
 * ({@code ACCEPTED}: the return day moved) or declines it ({@code DECLINED}), the renter withdraws it
 * ({@code WITHDRAWN}), or the trip ended on its booked return day before anyone answered ({@code LAPSED}).
 */
public enum EarlyReturnStatus {
    REQUESTED,
    ACCEPTED,
    DECLINED,
    WITHDRAWN,
    LAPSED
}
