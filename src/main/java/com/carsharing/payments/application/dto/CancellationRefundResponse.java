package com.carsharing.payments.application.dto;

/**
 * What the renter would get back if they cancelled their booking now (refund policy of their payment).
 *
 * @param charged    whether they were charged yet; if not, cancelling releases the hold and nothing is charged
 * @param amount     what the trip costs
 * @param refund     what would be paid back (zero when not charged)
 * @param fullRefund everything charged would be paid back
 */
public record CancellationRefundResponse(boolean charged, AmountResponse amount, AmountResponse refund,
                                         boolean fullRefund) {
}
