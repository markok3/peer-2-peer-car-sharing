package com.carsharing.claims;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * How the renter's payment of a claim stands, as Payments reports it.
 *
 * @param status                {@code DUE}, {@code PAYING}, {@code ACTION_REQUIRED}, {@code PROCESSING} or
 *                              {@code PAID}
 * @param payBy                 claims v3: when it becomes overdue (new trips refused, automatic charge)
 * @param overdue               claims v3: past {@code payBy} and still unpaid
 * @param autoChargeAllowed     claims v3: the renter agreed at checkout that their card may be charged
 * @param cardLast4             the card of the latest attempt, if any
 * @param nextAutomaticChargeAt claims v3: when the card is charged next; {@code null} when it won't be
 * @param autoAttempts          claims v3: automatic charges tried
 * @param lastFailure           why the latest attempt failed, in the renter's words
 * @param escalatedAt           claims v3: when it went to our team for a decision on the renter's account
 * @param coveredAt             claims v3: when the platform's protection fund paid the host
 * @param fromDeposit           security deposit v1: what the trip's security deposit paid of {@code amount}
 * @param due                   what the renter pays: {@code amount} less {@code fromDeposit}
 */
public record ClaimPayment(UUID claimId, String status, BigDecimal amount, String currency, Instant paidAt,
                           Instant payBy, boolean overdue, boolean autoChargeAllowed, String cardLast4,
                           Instant nextAutomaticChargeAt, int autoAttempts, String lastFailure, Instant escalatedAt,
                           Instant coveredAt, BigDecimal fromDeposit, BigDecimal due) {
}
