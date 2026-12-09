package com.carsharing.balances.application.port;

import com.carsharing.balances.domain.model.GatewayReference;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.PayoutId;
import java.util.Map;

/**
 * Balances' port to the payout provider, in our words: payout account, onboarding session, transfer. Adapters:
 * {@code infrastructure.gateway.fake} (default, no network, no money) and {@code infrastructure.gateway.stripe}.
 * Every call that creates something carries an idempotency key made from our ids.
 */
public interface IPayoutGateway {

    /** {@code fake} or {@code stripe}: which onboarding component the browser shows. */
    String provider();

    /** Opens the host's payout account (once per host: the same host gets the same account back). */
    PayoutAccountState openAccount(HostId host, String contactEmail);

    /** What the provider says about the account now. */
    PayoutAccountState readAccount(GatewayReference account);

    /**
     * A short-lived token that lets the provider's onboarding component in the browser work on this account (and
     * show its bank deposits). Never stored or logged.
     */
    String startOnboardingSession(GatewayReference account);

    /**
     * Sends {@code amountMinor} to the account, taken from the renter's charged money {@code source} if known, grouped
     * with the renter's payment it comes from ({@code transferGroup}: a trip payment or a damage claim).
     */
    TransferResult transfer(PayoutId payout, String idempotencyKey, GatewayReference account, long amountMinor,
                            String currency, GatewayReference source, String transferGroup);

    /**
     * Checks the signature of a webhook (raw body) and tells which account it is about.
     *
     * @throws InvalidWebhookException when it is not the provider's or not readable
     */
    AccountEvent readAccountEvent(Map<String, String> headers, String body);
}
