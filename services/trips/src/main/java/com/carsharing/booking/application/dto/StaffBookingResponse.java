package com.carsharing.booking.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * A booking as staff see it (support v6): what its renter and host see (the pick-up spot once confirmed) plus the
 * payment hold it was placed with and when the host answered and the reminders went out.
 */
public record StaffBookingResponse(BookingResponse booking, UUID paymentAuthorizationId, Instant answeredAt,
                                   Instant pickUpRemindedAt, Instant returnRemindedAt) {
}
