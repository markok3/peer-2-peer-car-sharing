package com.carsharing.balances.infrastructure.gateway.stripe;

import com.carsharing.balances.application.config.BalancesProperties;
import com.carsharing.balances.application.port.AccountEvent;
import com.carsharing.balances.application.port.IPayoutGateway;
import com.carsharing.balances.application.port.InvalidWebhookException;
import com.carsharing.balances.application.port.PayoutAccountRefusedException;
import com.carsharing.balances.application.port.PayoutAccountState;
import com.carsharing.balances.application.port.PayoutProviderUnavailableException;
import com.carsharing.balances.application.port.TransferResult;
import com.carsharing.balances.domain.model.GatewayReference;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.PayoutId;
import com.stripe.StripeClient;
import com.stripe.events.V2CoreAccountIncludingConfigurationRecipientCapabilityStatusUpdatedEventNotification;
import com.stripe.events.V2CoreAccountIncludingConfigurationRecipientUpdatedEventNotification;
import com.stripe.events.V2CoreAccountIncludingRequirementsUpdatedEventNotification;
import com.stripe.events.V2CoreAccountUpdatedEventNotification;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.AccountSession;
import com.stripe.model.Transfer;
import com.stripe.model.v2.core.Account;
import com.stripe.model.v2.core.Event;
import com.stripe.model.v2.core.EventNotification;
import com.stripe.net.RequestOptions;
import com.stripe.param.AccountSessionCreateParams;
import com.stripe.param.TransferCreateParams;
import com.stripe.param.v2.core.AccountCreateParams;
import com.stripe.param.v2.core.AccountRetrieveParams;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Balances' Stripe adapter ({@code app.balances.gateway=stripe}): the only class of Balances that knows Stripe
 * (payments plan v3, sections 0 and 4.4–4.5).
 * <ul>
 *   <li>Payout account = an Accounts v2 connected account with the {@code recipient} configuration requesting
 *       {@code stripe_balance.stripe_transfers}, Express dashboard, fees and losses collected by the platform. No
 *       {@code merchant}/{@code card_payments}: hosts receive transfers, they don't take payments. Metadata: our host
 *       id only; the contact email comes from Hosts.</li>
 *   <li>Ready = {@code configuration.recipient.capabilities.stripe_balance.stripe_transfers.status == active}, read
 *       from Stripe every time (never {@code payouts_enabled}/{@code charges_enabled}).</li>
 *   <li>Onboarding = an Account Session with {@code account_onboarding}, {@code notification_banner} and
 *       {@code payouts}; its client secret goes to the browser once, never stored or logged.</li>
 *   <li>Payout = a Transfer to the account with {@code source_transaction} = the trip's charge (it waits for that
 *       money instead of the platform's balance) and {@code transfer_group} = the booking. Never
 *       {@code application_fee_amount}: the platform keeps its fee by sending less.</li>
 *   <li>Webhooks = thin events ({@code v2.core.account[...]}), signature checked on the raw body with the endpoint's
 *       secret; only the account id is taken, the account is re-read.</li>
 * </ul>
 * Logs carry our ids and Stripe object ids, never client secrets, emails or bank details.
 */
@Component
@ConditionalOnProperty(name = "app.balances.gateway", havingValue = "stripe")
public class StripePayoutGateway implements IPayoutGateway {

    private static final Logger log = LoggerFactory.getLogger(StripePayoutGateway.class);

    private final StripeClient stripe;
    private final BalancesProperties properties;

    public StripePayoutGateway(BalancesProperties properties) {
        this.properties = properties;
        this.stripe = StripeKeys.client(properties);
    }

    @Override
    public String provider() {
        return "stripe";
    }

    @Override
    public PayoutAccountState openAccount(HostId host, String contactEmail) {
        AccountCreateParams.Builder params = AccountCreateParams.builder()
                .setDashboard(AccountCreateParams.Dashboard.EXPRESS)
                .setDefaults(AccountCreateParams.Defaults.builder()
                        .setCurrency(properties.currency().toLowerCase(Locale.ROOT))
                        .setResponsibilities(AccountCreateParams.Defaults.Responsibilities.builder()
                                .setFeesCollector(AccountCreateParams.Defaults.Responsibilities.FeesCollector.APPLICATION)
                                .setLossesCollector(AccountCreateParams.Defaults.Responsibilities.LossesCollector.APPLICATION)
                                .build())
                        .build())
                .setConfiguration(AccountCreateParams.Configuration.builder()
                        .setRecipient(AccountCreateParams.Configuration.Recipient.builder()
                                .setCapabilities(AccountCreateParams.Configuration.Recipient.Capabilities.builder()
                                        .setStripeBalance(AccountCreateParams.Configuration.Recipient.Capabilities
                                                .StripeBalance.builder()
                                                .setStripeTransfers(AccountCreateParams.Configuration.Recipient
                                                        .Capabilities.StripeBalance.StripeTransfers.builder()
                                                        .setRequested(true)
                                                        .build())
                                                .build())
                                        .build())
                                .build())
                        .build())
                .addInclude(AccountCreateParams.Include.CONFIGURATION__RECIPIENT)
                .addInclude(AccountCreateParams.Include.REQUIREMENTS)
                .putMetadata("host_id", host.toString());
        if (Objects.nonNull(contactEmail) && !contactEmail.isBlank()) {
            params.setContactEmail(contactEmail);
        }
        params.setIdentity(AccountCreateParams.Identity.builder()   // required by Stripe, checked by StripeKeys
                .setCountry(properties.payoutCountry().toLowerCase(Locale.ROOT))
                .build());
        Account account = callRefusable("open payout account", () -> stripe.v2().core().accounts().create(params.build(),
                idempotent("payout-account:" + host)));
        log.info("Opened payout account {} for host {}", account.getId(), host);
        return toState(account);
    }

    @Override
    public PayoutAccountState readAccount(GatewayReference account) {
        AccountRetrieveParams params = AccountRetrieveParams.builder()
                .addInclude(AccountRetrieveParams.Include.CONFIGURATION__RECIPIENT)
                .addInclude(AccountRetrieveParams.Include.REQUIREMENTS)
                .build();
        return toState(call("read payout account", () -> stripe.v2().core().accounts().retrieve(account.value(),
                params, RequestOptions.getDefault())));
    }

    @Override
    public String startOnboardingSession(GatewayReference account) {
        AccountSessionCreateParams params = AccountSessionCreateParams.builder()
                .setAccount(account.value())
                .setComponents(AccountSessionCreateParams.Components.builder()
                        .setAccountOnboarding(AccountSessionCreateParams.Components.AccountOnboarding.builder()
                                .setEnabled(true)
                                .setFeatures(AccountSessionCreateParams.Components.AccountOnboarding.Features
                                        .builder().setExternalAccountCollection(true).build())
                                .build())
                        .setNotificationBanner(AccountSessionCreateParams.Components.NotificationBanner.builder()
                                .setEnabled(true)
                                .setFeatures(AccountSessionCreateParams.Components.NotificationBanner.Features
                                        .builder().setExternalAccountCollection(true).build())
                                .build())
                        .setPayouts(AccountSessionCreateParams.Components.Payouts.builder()
                                .setEnabled(true)
                                .setFeatures(AccountSessionCreateParams.Components.Payouts.Features.builder()
                                        .setExternalAccountCollection(true)
                                        .setEditPayoutSchedule(false)
                                        .setInstantPayouts(false)
                                        .setStandardPayouts(true)
                                        .build())
                                .build())
                        .build())
                .build();
        AccountSession session = callRefusable("start onboarding session", () -> stripe.v1().accountSessions().create(params,
                RequestOptions.getDefault()));
        return session.getClientSecret();
    }

    @Override
    public TransferResult transfer(PayoutId payout, String idempotencyKey, GatewayReference account, long amountMinor,
                                   String currency, GatewayReference source, UUID tripPayment) {
        TransferCreateParams.Builder params = TransferCreateParams.builder()
                .setAmount(amountMinor)
                .setCurrency(currency.toLowerCase(Locale.ROOT))
                .setDestination(account.value())
                .setTransferGroup("trip_payment_" + tripPayment)   // the same group as the renter's payment
                .putMetadata("payout_id", payout.toString());
        if (Objects.nonNull(source)) {
            params.setSourceTransaction(source.value());
        }
        try {
            Transfer transfer = stripe.v1().transfers().create(params.build(), idempotent(idempotencyKey));
            if (!Objects.equals(transfer.getAmount(), amountMinor)
                    || !account.value().equals(transfer.getDestination())) {
                log.error("Transfer {} for payout {} differs from what was asked", transfer.getId(), payout);
                throw new PayoutProviderUnavailableException("Stripe returned another transfer than asked", null);
            }
            log.info("Sent transfer {} for payout {}", transfer.getId(), payout);
            return TransferResult.sent(new GatewayReference(transfer.getId()));
        } catch (InvalidRequestException refused) {
            // For example: the account can't receive transfers, or the source charge isn't usable.
            log.warn("Transfer for payout {} refused: code {}, request {}", payout, refused.getCode(),
                    refused.getRequestId());
            return TransferResult.refused(Optional.ofNullable(refused.getStripeError())
                    .map(error -> error.getMessage()).orElse("refused by Stripe"));
        } catch (StripeException ex) {
            throw unavailable("transfer", ex);
        }
    }

    @Override
    public AccountEvent readAccountEvent(Map<String, String> headers, String body) {
        String signature = headers.get("stripe-signature");
        if (Objects.isNull(signature) || signature.isBlank()) {
            throw new InvalidWebhookException("no Stripe-Signature header");
        }
        EventNotification notification;
        try {
            notification = stripe.parseEventNotification(body, signature,
                    properties.stripe().accountsWebhookSecret());
        } catch (SignatureVerificationException ex) {
            throw new InvalidWebhookException("bad or stale signature");
        } catch (RuntimeException ex) {
            throw new InvalidWebhookException("unreadable event");
        }
        if (Boolean.TRUE.equals(notification.getLivemode()) && !properties.liveMode()) {
            throw new InvalidWebhookException("live event " + notification.getId() + " while live mode is off");
        }
        String type = Objects.requireNonNullElse(notification.getType(), "");
        GatewayReference account = relatedAccount(notification);
        return new AccountEvent(notification.getId(), type, account);
    }

    /** The account a {@code v2.core.account[...]} notification is about (its related object), or null. */
    private static GatewayReference relatedAccount(EventNotification notification) {
        Event.RelatedObject related = switch (notification) {
            case V2CoreAccountIncludingRequirementsUpdatedEventNotification event -> event.getRelatedObject();
            case V2CoreAccountIncludingConfigurationRecipientCapabilityStatusUpdatedEventNotification event ->
                    event.getRelatedObject();
            case V2CoreAccountIncludingConfigurationRecipientUpdatedEventNotification event ->
                    event.getRelatedObject();
            case V2CoreAccountUpdatedEventNotification event -> event.getRelatedObject();
            default -> null;
        };
        return Objects.isNull(related) || Objects.isNull(related.getId()) ? null
                : new GatewayReference(related.getId());
    }

    private static PayoutAccountState toState(Account account) {
        String transfers = Optional.ofNullable(account.getConfiguration())
                .map(Account.Configuration::getRecipient)
                .map(Account.Configuration.Recipient::getCapabilities)
                .map(Account.Configuration.Recipient.Capabilities::getStripeBalance)
                .map(Account.Configuration.Recipient.Capabilities.StripeBalance::getStripeTransfers)
                .map(Account.Configuration.Recipient.Capabilities.StripeBalance.StripeTransfers::getStatus)
                .orElse("");
        int due = Optional.ofNullable(account.getRequirements())
                .map(Account.Requirements::getEntries)
                .map(List::size)
                .orElse(0);
        return new PayoutAccountState(new GatewayReference(account.getId()), "active".equals(transfers), due);
    }

    private static RequestOptions idempotent(String key) {
        return RequestOptions.builder().setIdempotencyKey(key).build();
    }

    private <T> T call(String what, StripeCall<T> call) {
        try {
            return call.run();
        } catch (StripeException ex) {
            throw unavailable(what, ex);
        }
    }

    /**
     * Like {@link #call}, but a request Stripe refused (4xx other than 429: our account set-up does not allow it, for
     * example a country the platform cannot open accounts in) is a {@link PayoutAccountRefusedException}, not a
     * provider outage: retrying would not help. Network errors, 429 and 5xx stay "unavailable".
     */
    private <T> T callRefusable(String what, StripeCall<T> call) {
        try {
            return call.run();
        } catch (InvalidRequestException ex) {
            log.error("Stripe refused '{}': status {}, code {}, request {}", what, ex.getStatusCode(), ex.getCode(),
                    ex.getRequestId());
            return refusedOrUnavailable(what, ex);
        } catch (StripeException ex) {
            throw unavailable(what, ex);
        }
    }

    private static <T> T refusedOrUnavailable(String what, InvalidRequestException ex) {
        Integer status = ex.getStatusCode();
        if (Objects.nonNull(status) && status >= 400 && status < 500 && status != 429) {
            throw new PayoutAccountRefusedException("Stripe refused '" + what + "' (code " + ex.getCode()
                    + ", request " + ex.getRequestId() + ")", ex);
        }
        throw unavailable(what, ex);
    }

    private static PayoutProviderUnavailableException unavailable(String what, StripeException ex) {
        log.error("Stripe call '{}' failed: status {}, code {}, request {}", what, ex.getStatusCode(), ex.getCode(),
                ex.getRequestId());
        return new PayoutProviderUnavailableException("Stripe call '" + what + "' failed", ex);
    }

    @FunctionalInterface
    private interface StripeCall<T> {
        T run() throws StripeException;
    }
}
