package com.carsharing.booking.domain.enums;

/**
 * How a car is booked: {@code INSTANT} (confirmed at once) or {@code REQUEST} (the host accepts or declines).
 * Booking's own copy of Listing's booking mode.
 */
public enum BookingMode {
    INSTANT,
    REQUEST
}
