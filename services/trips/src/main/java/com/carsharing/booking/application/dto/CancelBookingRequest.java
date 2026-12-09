package com.carsharing.booking.application.dto;

import com.carsharing.booking.domain.enums.CancellationReason;
import jakarta.validation.constraints.Size;

/**
 * @param reason  why; required when the host cancels
 * @param message optional, shown to the other side
 */
public record CancelBookingRequest(CancellationReason reason, @Size(max = 500) String message) {
}
