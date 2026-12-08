package com.carsharing.balances.application.service;

import com.carsharing.balances.application.dto.HostEarningResponse;
import com.carsharing.balances.application.dto.StaffHostMoneyResponse;
import java.util.List;
import java.util.UUID;

/** What staff may read of hosts' money (support side). Read-only: nothing here changes a balance. */
public interface IStaffBalanceService {

    /** A host's balance, payout account, earnings and payouts. */
    StaffHostMoneyResponse hostMoney(UUID hostId);

    /** The host's earnings from one trip: the trip itself and any damage claim paid for it. */
    List<HostEarningResponse> earningsOfTrip(UUID bookingId);
}
