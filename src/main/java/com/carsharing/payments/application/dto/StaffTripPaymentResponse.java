package com.carsharing.payments.application.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A trip's payment as staff see it (support v6): what was held and charged, what went back and why, disputes, and
 * how much an agent may still give back as goodwill before a supervisor must.
 *
 * @param refundable            charged minus paid back minus refunds on their way
 * @param goodwillRefunded      goodwill given so far (refunds that didn't fail)
 * @param agentGoodwillLeft     what an agent may still give as goodwill for this trip
 */
public record StaffTripPaymentResponse(UUID id, UUID bookingId, UUID renterId, UUID hostId, String carName,
                                       String status, AmountResponse amount, AmountResponse deliveryFee,
                                       AmountResponse refunded, AmountResponse refundable,
                                       AmountResponse goodwillRefunded, AmountResponse agentGoodwillLeft,
                                       TripPaymentResponse.CardLabel card, Instant authorizedAt, Instant capturedAt,
                                       Instant voidedAt, String voidReason, String failureReason,
                                       List<StaffRefundResponse> refunds, List<StaffDisputeResponse> disputes) {
}
