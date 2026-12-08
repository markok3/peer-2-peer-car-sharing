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
 */
public record ClaimChargeResponse(UUID claimId, UUID bookingId, String carName, AmountResponse amount, String status,
                                  String cardBrand, String cardLast4, String lastFailure, Instant dueSince,
                                  Instant paidAt, String clientToken) {

    @Override
    public String toString() {
        return "ClaimChargeResponse[claimId=" + claimId + ", status=" + status + ", amount=" + amount
                + ", clientToken=***]";
    }
}
