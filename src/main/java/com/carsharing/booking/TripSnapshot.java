package com.carsharing.booking;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Published language of {@link Trips}: plain values only, no domain types.
 *
 * @param listingId the booked car (Listing's id)
 * @param startDate the pick-up day
 * @param endDate   the return day: the early return day the host agreed to while the trip runs, if any (the
 *                  check-out opens that day)
 * @param checkOutFrom the first day the renter may check out and end the trip: the return day, or the pick-up day
 *                     while Booking's development setting same-day return is on
 * @param status    the booking's status: {@code REQUESTED}, {@code CONFIRMED}, {@code IN_PROGRESS}, {@code COMPLETED},
 *                  {@code CANCELLED}, {@code DECLINED} or {@code EXPIRED}
 * @param carName   the car as the renter booked it; {@code null} on bookings before booking plan v5
 * @param delivery  delivery v1: {@code ADDRESS} or {@code AIRPORT} when the host brings the car, {@code null} when
 *                  the renter picks it up at its spot
 */
public record TripSnapshot(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, LocalDate startDate, LocalDate endDate,
                           String status, String carName, String delivery, LocalDate checkOutFrom) {
}
