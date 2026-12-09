package com.carsharing.booking.domain.enums;

/**
 * Where a booking is. A request ({@code REQUESTED}) holds no dates; it becomes {@code CONFIRMED} when the host
 * accepts, or ends as {@code DECLINED} or {@code EXPIRED}. An instant booking starts {@code CONFIRMED}. The renter
 * starts the trip at pick-up ({@code IN_PROGRESS}) and ends it at return ({@code COMPLETED}).
 */
public enum BookingStatus {
    REQUESTED,
    CONFIRMED,
    IN_PROGRESS,
    DECLINED,
    EXPIRED,
    CANCELLED,
    COMPLETED
}
