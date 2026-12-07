package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

/**
 * {@code startDate} is the pick-up day, {@code endDate} the return day. {@code paymentAuthorizationId} is the
 * authorized payment hold from {@code POST /api/v1/payments/me/trip-authorizations} for exactly this car and these
 * dates.
 */
public record CreateBookingRequest(
        @NotNull UUID listingId,
        @NotNull @FutureOrPresent LocalDate startDate,
        @NotNull LocalDate endDate,
        UUID paymentAuthorizationId
) {
}
