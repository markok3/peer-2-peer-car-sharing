package com.carsharing.claims.application.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * How the renter's payment of what they owe stands (claims v2), from Payments.
 *
 * @param status {@code DUE}, {@code PAYING}, {@code ACTION_REQUIRED}, {@code PROCESSING} or {@code PAID}
 * @see com.carsharing.claims.ClaimPayment for the collection fields (claims v3) and the deposit's part (security
 *      deposit v1)
 */
public record ClaimPaymentResponse(String status, BigDecimal amount, String currency, Instant paidAt, Instant payBy,
                                   boolean overdue, boolean autoChargeAllowed, String cardLast4,
                                   Instant nextAutomaticChargeAt, int autoAttempts, String lastFailure,
                                   Instant escalatedAt, Instant coveredAt, BigDecimal fromDeposit,
                                   BigDecimal due) {
}
