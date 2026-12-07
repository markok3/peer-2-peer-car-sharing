package com.carsharing.balances.application.service;

import com.carsharing.balances.application.dto.EarningsHistoryResponse;
import com.carsharing.balances.application.dto.HostBalanceResponse;
import com.carsharing.balances.application.dto.HostEarningResponse;
import java.util.List;
import java.util.UUID;

/** What a host sees of their money. */
public interface IHostBalanceService {

    HostBalanceResponse balanceOf(UUID hostId);

    List<HostEarningResponse> earningsOf(UUID hostId);

    /**
     * What the host earned month by month and car by car (host dashboard v1).
     *
     * @param months 1 to 24 calendar months, the current one included
     */
    EarningsHistoryResponse earningsHistoryOf(UUID hostId, int months);
}
