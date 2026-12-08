package com.carsharing.payments.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * A trip's security deposit as its renter, its host and our team see it (security deposit v1).
 *
 * @param status         AWAITING_HOLD, ACTION_REQUIRED, HELD, CAPTURING, CHARGED, APPLIED, RELEASED, LAPSED or
 *                       CANCELLED
 * @param holdFrom       from when the renter can place the hold (the day before pick-up)
 * @param holdExpiresAt  until when the card network keeps the current hold; renewed before that while needed
 * @param renewalNeeded  the renter should renew the hold themselves now (the bank refused to renew it without them)
 * @param releaseAt      when it is let go unless a claim is filed first (24 hours after the return)
 * @param claimId        the damage claim it is kept for
 * @param captured       money taken from the hold (for a claim); zero when none
 * @param applied        what went to the claim
 * @param refunded       what went back to the card
 * @param refundStatus   PENDING, SUCCEEDED or FAILED once something goes back; {@code null} otherwise
 * @param clientToken    only right after the renter placed it and the bank wants 3-D Secure; never stored
 */
public record SecurityDepositResponse(
        UUID bookingId,
        String status,
        AmountResponse amount,
        String cardBrand,
        String cardLast4,
        Instant holdFrom,
        Instant heldAt,
        Instant holdExpiresAt,
        boolean renewalNeeded,
        String lastFailure,
        Instant releaseAt,
        Instant closedAt,
        UUID claimId,
        AmountResponse captured,
        AmountResponse applied,
        AmountResponse refunded,
        String refundStatus,
        String clientToken
) {

    @Override
    public String toString() {
        return "SecurityDepositResponse[bookingId=" + bookingId + ", status=" + status + ", clientToken=***]";
    }
}
