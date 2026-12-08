package com.carsharing.payments.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * What the renter owes for a damage claim and where paying it is (claims v2).
 *
 * @param status      {@code DUE} (pay now; {@code lastFailure} says why the last attempt failed), {@code PAYING} or
 *                    {@code PROCESSING} (ask again), {@code ACTION_REQUIRED} (run 3-D Secure with
 *                    {@code clientToken}, then confirm) or {@code PAID}
 * @param clientToken only for {@code ACTION_REQUIRED} right after paying; never stored. Sent with
 *                    {@code Cache-Control: no-store}
 * @param payBy                 claims v3: after this the claim is overdue (no bookings; automatic charge with consent)
 * @param overdue               past {@code payBy} and unpaid: the renter can't book
 * @param autoChargeAllowed     the renter agreed at the trip's checkout to automatic charges
 * @param nextAutomaticChargeAt when the saved card is charged automatically next; {@code null} when not planned
 * @param autoAttempts          automatic charges tried so far
 * @param escalatedAt           when our team was asked to look at it
 * @param coveredAt             when the platform paid the host itself (the renter still owes it)
 * @param fromDeposit           security deposit v1: what the trip's security deposit paid of {@code amount}
 * @param due                   what the renter pays: {@code amount} less {@code fromDeposit}
 */
public record ClaimChargeResponse(UUID claimId, UUID bookingId, String carName, AmountResponse amount, String status,
                                  String cardBrand, String cardLast4, String lastFailure, Instant dueSince,
                                  Instant paidAt, String clientToken, Instant payBy, boolean overdue,
                                  boolean autoChargeAllowed, Instant nextAutomaticChargeAt, int autoAttempts,
                                  Instant escalatedAt, Instant coveredAt, AmountResponse fromDeposit,
                                  AmountResponse due) {

    @Override
    public String toString() {
        return "ClaimChargeResponse[claimId=" + claimId + ", status=" + status + ", amount=" + amount
                + ", clientToken=***]";
    }
}
