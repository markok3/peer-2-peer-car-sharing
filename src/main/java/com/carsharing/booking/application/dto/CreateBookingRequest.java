package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

/**
 * {@code startDate} is the pick-up day, {@code endDate} the return day.
 */
public record CreateBookingRequest(
        @NotNull UUID listingId,
        @NotNull @FutureOrPresent LocalDate startDate,
        @NotNull LocalDate endDate
) {
}
