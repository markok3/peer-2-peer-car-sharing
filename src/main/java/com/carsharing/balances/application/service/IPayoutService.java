package com.carsharing.balances.application.service;

import com.carsharing.balances.application.dto.PayoutResponse;
import com.carsharing.balances.domain.model.HostEarningId;
import java.util.List;
import java.util.UUID;

/** Sending released earnings to hosts' payout accounts. */
public interface IPayoutService {

    /** Released earnings not paid out yet. */
    List<HostEarningId> payable();

    /**
     * Sends the earning to the host's payout account if it may be sent now (account ready, payouts not stopped).
     * Safe to repeat: one payout per earning, the same transfer for a repeated attempt.
     */
    void payOut(HostEarningId earningId);

    /** The host's latest payouts, newest first. */
    List<PayoutResponse> mine(UUID hostId);
}
