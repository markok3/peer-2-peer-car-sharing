package com.carsharing.booking.domain.enums;

/**
 * Where a booking is. A request ({@code REQUESTED}) holds no dates; it becomes {@code CONFIRMED} when the host
 * accepts, or ends as {@code DECLINED} or {@code EXPIRED}. An instant booking starts {@code CONFIRMED}.
 */
public enum BookingStatus {
    REQUESTED,
    CONFIRMED,
    DECLINED,
    EXPIRED,
    CANCELLED,
    COMPLETED
}
