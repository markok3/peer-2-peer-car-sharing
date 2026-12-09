package com.carsharing.balances.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * Everything Balances knows about a host's money, for staff (read-only): the balance, the payout account's state,
 * the latest 100 earnings (trips and damage claims, newest first) and the latest 100 payouts.
 */
public record StaffHostMoneyResponse(UUID hostId, HostBalanceResponse balance, PayoutAccountResponse payoutAccount,
                                     List<HostEarningResponse> earnings, List<StaffPayoutResponse> payouts) {
}
