package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.Size;

/**
 * @param message optional, shown to the renter
 */
public record DeclineBookingRequest(@Size(max = 500) String message) {
}
