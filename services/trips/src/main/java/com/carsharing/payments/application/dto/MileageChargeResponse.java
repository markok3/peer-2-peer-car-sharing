package com.carsharing.payments.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * What a trip's extra kilometres cost and where paying and disputing them stand (extra mileage v1), as the trip's
 * renter and host see it.
 *
 * @param status          {@code DUE} (the renter pays on the trip's page; {@code lastFailure} says why the last
 *                        attempt failed), {@code PAYING} or {@code PROCESSING} (ask again), {@code ACTION_REQUIRED}
 *                        (run 3-D Secure with {@code clientToken}, then confirm), {@code PAID} or {@code WAIVED}
 * @param amount          extra km × fee per km
 * @param owed            what the renter owes: {@code amount}, or what our team decided
 * @param due             what is still to pay now (0 once paid or waived)
 * @param paid            what the card was charged
 * @param automatic       paid by the automatic charge at check-out
 * @param clientToken     only for {@code ACTION_REQUIRED} right after paying; never stored. Sent with
 *                        {@code Cache-Control: no-store}
 * @param disputable      the renter may still dispute it (until {@code disputeUntil})
 * @param dispute         the renter's dispute and our team's decision; {@code null} when not disputed
 * @param refund          what went back to the card after the decision; {@code null} when nothing does
 */
public record MileageChargeResponse(
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        String carName,
        String status,
        int pickUpOdometerKm,
        int returnOdometerKm,
        int drivenKm,
        int includedKm,
        int extraKm,
        AmountResponse feePerKm,
        AmountResponse amount,
        AmountResponse owed,
        AmountResponse due,
        AmountResponse paid,
        String cardBrand,
        String cardLast4,
        String lastFailure,
        Instant openedAt,
        Instant paidAt,
        boolean automatic,
        String clientToken,
        boolean disputable,
        Instant disputeUntil,
        Dispute dispute,
        Refund refund
) {

    /**
     * @param status {@code OPEN}, {@code UPHELD}, {@code REDUCED} or {@code CANCELLED}
     * @param note   our team's note to both sides, once decided
     */
    public record Dispute(String status, String reason, Instant disputedAt, String note, Instant decidedAt) {
    }

    /** @param status {@code PENDING}, {@code SUCCEEDED} or {@code FAILED} */
    public record Refund(AmountResponse amount, String status, Instant refundedAt) {
    }

    public MileageChargeResponse withClientToken(String token) {
        return new MileageChargeResponse(bookingId, renterId, hostId, carName, status, pickUpOdometerKm,
                returnOdometerKm, drivenKm, includedKm, extraKm, feePerKm, amount, owed, due, paid, cardBrand,
                cardLast4, lastFailure, openedAt, paidAt, automatic, token, disputable, disputeUntil, dispute, refund);
    }

    @Override
    public String toString() {
        return "MileageChargeResponse[bookingId=" + bookingId + ", status=" + status + ", amount=" + amount
                + ", clientToken=***]";
    }
}
