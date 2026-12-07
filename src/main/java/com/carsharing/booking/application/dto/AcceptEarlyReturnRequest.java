package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * The host accepts the renter's early return.
 *
 * @param refundAmount what to give back for the unused days, in the trip's currency; {@code null} or 0 for nothing
 * @param message      optional note to the renter
 */
public record AcceptEarlyReturnRequest(@PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal refundAmount,
                                       @Size(max = 500) String message) {
}
