package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * The renter asks to return the car early.
 *
 * @param returnDate the new return day, before the booked one
 * @param message    optional note to the host
 */
public record RequestEarlyReturnRequest(@NotNull LocalDate returnDate, @Size(max = 500) String message) {
}
