package com.carsharing.claims;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * How the renter's payment of a claim stands, as Payments reports it.
 *
 * @param status {@code DUE}, {@code PAYING}, {@code ACTION_REQUIRED}, {@code PROCESSING} or {@code PAID}
 */
public record ClaimPayment(UUID claimId, String status, BigDecimal amount, String currency, Instant paidAt) {
}
