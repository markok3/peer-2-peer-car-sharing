package com.carsharing.booking.application.dto;

import com.carsharing.booking.domain.enums.CancellationReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Our team cancels a trip (support v6).
 *
 * @param reason  why, shown to the renter and the host
 * @param message optional words to both of them
 */
public record SupportCancelBookingRequest(@NotNull CancellationReason reason, @Size(max = 1000) String message) {
}
