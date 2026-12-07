package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.config.BalancesProperties;
import com.carsharing.balances.application.dto.EarningsHistoryResponse;
import com.carsharing.balances.application.dto.HostBalanceResponse;
import com.carsharing.balances.application.dto.HostEarningResponse;
import com.carsharing.balances.application.mapper.BalancesDtoMapper;
import com.carsharing.balances.application.service.IHostBalanceService;
import com.carsharing.balances.domain.model.EarningsHistory;
import com.carsharing.balances.domain.model.HostBalance;
import com.carsharing.balances.domain.model.HostBalanceId;
import com.carsharing.balances.domain.model.HostEarning;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.repository.HostBalanceRepository;
import com.carsharing.balances.domain.repository.HostEarningRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only: a host only ever sees their own balance and earnings (the id is always the caller's). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HostBalanceServiceImpl implements IHostBalanceService {

    private final HostBalanceRepository balances;
    private final HostEarningRepository earnings;
    private final BalancesProperties properties;
    private final BalancesDtoMapper mapper;
    private final Clock clock;

    @Override
    public HostBalanceResponse balanceOf(UUID hostId) {
        HostBalanceId id = HostBalanceId.of(new HostId(hostId), properties.currency());
        return mapper.toResponse(balances.findById(id).orElseGet(() -> HostBalance.open(id)));
    }

    @Override
    public List<HostEarningResponse> earningsOf(UUID hostId) {
        return mapper.toResponses(earnings.findTop100ByHostIdOrderByChargedAtDesc(new HostId(hostId)));
    }

    @Override
    public EarningsHistoryResponse earningsHistoryOf(UUID hostId, int months) {
        LocalDate today = LocalDate.now(clock.withZone(properties.zone()));
        List<HostEarning> trips = earnings.findByHostIdAndTripStartGreaterThanEqual(new HostId(hostId),
                EarningsHistory.firstDayNeeded(months, today));
        return mapper.toHistoryResponse(EarningsHistory.of(trips, properties.currency(), months, today));
    }
}
