package com.carsharing.balances.application.service;

import com.carsharing.balances.application.dto.HostBalanceResponse;
import com.carsharing.balances.application.dto.HostEarningResponse;
import java.util.List;
import java.util.UUID;

/** What a host sees of their money. */
public interface IHostBalanceService {

    HostBalanceResponse balanceOf(UUID hostId);

    List<HostEarningResponse> earningsOf(UUID hostId);
}
