package com.carsharing.balances.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A payout as staff see it: what the host sees, plus how many times it was tried and why the provider refused it.
 *
 * @param attempts      how many times it was sent to the provider (at most 5, then staff are told)
 * @param failureReason the provider's last refusal, {@code null} when it never failed
 */
public record StaffPayoutResponse(UUID id, UUID bookingId, UUID earningId, String carName, LocalDate tripStart,
                                  LocalDate tripEnd, AmountResponse amount, String status, int attempts,
                                  Instant requestedAt, Instant sentAt, Instant failedAt, String failureReason) {
}
