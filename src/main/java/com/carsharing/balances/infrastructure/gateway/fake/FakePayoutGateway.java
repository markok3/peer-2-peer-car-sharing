package com.carsharing.balances.infrastructure.gateway.fake;

import com.carsharing.balances.application.port.AccountEvent;
import com.carsharing.balances.application.port.IPayoutGateway;
import com.carsharing.balances.application.port.InvalidWebhookException;
import com.carsharing.balances.application.port.PayoutAccountState;
import com.carsharing.balances.application.port.TransferResult;
import com.carsharing.balances.domain.model.GatewayReference;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.PayoutId;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development without a provider ({@code app.balances.gateway=fake}, the default): no network, no money.
 * A new account is still onboarding; read again (after the browser's test onboarding) it is ready. Every transfer
 * succeeds. Webhooks are refused: there is no provider to send them.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.balances.gateway", havingValue = "fake", matchIfMissing = true)
public class FakePayoutGateway implements IPayoutGateway {

    @Override
    public String provider() {
        return "fake";
    }

    @Override
    public PayoutAccountState openAccount(HostId host, String contactEmail) {
        return new PayoutAccountState(new GatewayReference("fake_account_" + host), false, 1);
    }

    @Override
    public PayoutAccountState readAccount(GatewayReference account) {
        return new PayoutAccountState(account, true, 0);
    }

    @Override
    public String startOnboardingSession(GatewayReference account) {
        return "fake_onboarding_" + account;
    }

    @Override
    public TransferResult transfer(PayoutId payout, String idempotencyKey, GatewayReference account, long amountMinor,
                                   String currency, GatewayReference source, UUID tripPayment) {
        log.info("Fake transfer of {} {} to {} for payout {}", amountMinor, currency, account, payout);
        return TransferResult.sent(new GatewayReference("fake_transfer_" + idempotencyKey));
    }

    @Override
    public AccountEvent readAccountEvent(Map<String, String> headers, String body) {
        throw new InvalidWebhookException("the fake payout provider sends no webhooks");
    }
}
