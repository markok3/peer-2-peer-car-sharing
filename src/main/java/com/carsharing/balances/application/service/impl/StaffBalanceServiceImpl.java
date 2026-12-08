package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.dto.HostEarningResponse;
import com.carsharing.balances.application.dto.StaffHostMoneyResponse;
import com.carsharing.balances.application.mapper.BalancesDtoMapper;
import com.carsharing.balances.application.service.IHostBalanceService;
import com.carsharing.balances.application.service.IPayoutAccountService;
import com.carsharing.balances.application.service.IStaffBalanceService;
import com.carsharing.balances.domain.model.BookingId;
import com.carsharing.balances.domain.model.HostEarning;
import com.carsharing.balances.domain.model.HostEarningId;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.repository.HostEarningRepository;
import com.carsharing.balances.domain.repository.PayoutRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffBalanceServiceImpl implements IStaffBalanceService {

    private final IHostBalanceService hostBalances;
    private final IPayoutAccountService payoutAccounts;
    private final HostEarningRepository earnings;
    private final PayoutRepository payouts;
    private final BalancesDtoMapper mapper;

    @Override
    public StaffHostMoneyResponse hostMoney(UUID hostId) {
        HostId host = new HostId(hostId);
        List<HostEarning> latest = earnings.findTop100ByHostIdOrderByChargedAtDesc(host);
        Map<HostEarningId, HostEarning> byId = latest.stream()
                .collect(Collectors.toMap(HostEarning::getId, Function.identity()));
        return new StaffHostMoneyResponse(hostId, hostBalances.balanceOf(hostId), payoutAccounts.mine(hostId),
                mapper.toResponses(latest),
                payouts.findTop100ByHostIdOrderByRequestedAtDesc(host).stream()
                        .map(payout -> mapper.toStaffResponse(payout, byId.get(payout.getEarningId())))
                        .toList());
    }

    @Override
    public List<HostEarningResponse> earningsOfTrip(UUID bookingId) {
        return mapper.toResponses(earnings.findByBookingIdOrderByChargedAtAsc(new BookingId(bookingId)));
    }
}
