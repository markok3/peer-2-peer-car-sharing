package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.Size;

/**
 * The host keeps the booked return day.
 *
 * @param message optional note to the renter
 */
public record DeclineEarlyReturnRequest(@Size(max = 500) String message) {
}
