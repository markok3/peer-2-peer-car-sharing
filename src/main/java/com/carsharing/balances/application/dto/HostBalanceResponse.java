package com.carsharing.balances.application.dto;

/**
 * A host's balance.
 *
 * @param pending   from trips not released yet (released 3 days after the trip)
 * @param available released and not sent yet; never below 0 (see {@code owed})
 * @param owed      what the host owes after a refund of money already sent; 0 normally
 * @param paidOut      sent to the host, ever
 * @param underDispute held back by renters' banks for disputed trips until they decide
 * @param frozen       payouts are stopped for now
 * @param frozenReason why, in words for the host; {@code null} when not frozen
 */
public record HostBalanceResponse(AmountResponse pending, AmountResponse available, AmountResponse owed,
                                  AmountResponse paidOut, AmountResponse underDispute, boolean frozen,
                                  String frozenReason) {
}
