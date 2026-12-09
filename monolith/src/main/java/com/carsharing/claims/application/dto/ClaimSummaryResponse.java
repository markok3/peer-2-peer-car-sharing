package com.carsharing.claims.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A claim as lists show it. {@code owedAmount}: see {@link DamageClaimResponse}. */
public record ClaimSummaryResponse(UUID id, UUID bookingId, UUID listingId, String carName, UUID hostId,
                                   String hostName, UUID renterId, String renterName, LocalDate tripEndDate,
                                   String status, BigDecimal claimedAmount, BigDecimal owedAmount, String currency,
                                   int itemCount, Instant filedAt, Instant answerDueAt, Instant lastActivityAt,
                                   ClaimPaymentResponse payment) {
}
