package com.carsharing.balances.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One trip's earning sent to the host's payout account.
 *
 * @param status REQUESTED (on its way), SENT, FAILED (tried again on the next run) or OFFSET (it paid back what the
 *               host owed; nothing was sent)
 */
public record PayoutResponse(UUID id, UUID bookingId, String carName, LocalDate tripStart, LocalDate tripEnd,
                             AmountResponse amount, String status, Instant requestedAt, Instant sentAt) {
}
