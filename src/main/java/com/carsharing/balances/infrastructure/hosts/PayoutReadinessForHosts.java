package com.carsharing.balances.infrastructure.hosts;

import com.carsharing.balances.application.service.IPayoutAccountService;
import com.carsharing.hosts.PayoutReadiness;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Balances implements Hosts' port: a host can be paid once their payout account is ready. */
@Component
@RequiredArgsConstructor
public class PayoutReadinessForHosts implements PayoutReadiness {

    private final IPayoutAccountService payoutAccounts;

    @Override
    public boolean isReady(UUID hostId) {
        return payoutAccounts.isReady(hostId);
    }
}
