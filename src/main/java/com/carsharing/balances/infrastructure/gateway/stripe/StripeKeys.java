package com.carsharing.balances.infrastructure.gateway.stripe;

import com.carsharing.balances.application.config.BalancesProperties;
import com.stripe.StripeClient;
import java.util.Objects;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Balances' own Stripe client ({@code app.balances.gateway=stripe}; Payments has its own, so each module can be split
 * out alone). Refuses to start without the keys, with keys that don't look like Stripe's, and with a live key unless
 * {@code app.balances.live-mode=true}. The keys are never logged. Also refuses to start without the country of hosts'
 * payout accounts ({@code BALANCES_PAYOUT_COUNTRY}): Stripe needs it when an account is opened.
 */
final class StripeKeys {

    private static final Logger log = LoggerFactory.getLogger(StripeKeys.class);
    private static final Pattern COUNTRY = Pattern.compile("[A-Za-z]{2}");

    private StripeKeys() {
    }

    static StripeClient client(BalancesProperties properties) {
        String key = properties.stripe().secretKey();
        if (Objects.isNull(key) || key.isBlank()) {
            throw new IllegalStateException("STRIPE_SECRET_KEY is missing. Put it in .env.local (never in Git) "
                    + "or set app.balances.gateway=fake.");
        }
        boolean live = key.startsWith("sk_live_") || key.startsWith("rk_live_");
        boolean test = key.startsWith("sk_test_") || key.startsWith("rk_test_");
        if (!test && !live) {
            throw new IllegalStateException("STRIPE_SECRET_KEY is not a Stripe secret or restricted key.");
        }
        if (live && !properties.liveMode()) {
            throw new IllegalStateException("STRIPE_SECRET_KEY is a LIVE key. Use a test key (sk_test_/rk_test_), "
                    + "or set app.balances.live-mode=true in production only.");
        }
        String webhookSecret = properties.stripe().accountsWebhookSecret();
        if (Objects.isNull(webhookSecret) || !webhookSecret.startsWith("whsec_")) {
            throw new IllegalStateException("STRIPE_ACCOUNTS_WEBHOOK_SECRET is missing or is not a webhook signing "
                    + "secret (whsec_...). Locally it is printed by `stripe listen`.");
        }
        String country = properties.payoutCountry();
        if (Objects.isNull(country) || !COUNTRY.matcher(country).matches()) {
            throw new IllegalStateException("BALANCES_PAYOUT_COUNTRY is missing or is not a two-letter country code "
                    + "(for example US or DE). Stripe needs the country when a host's payout account is opened. "
                    + "Pick one the platform account can pay out to: a US sandbox platform can only open US accounts "
                    + "that receive transfers; EU hosts need an EU platform account.");
        }
        log.info("Balances use Stripe in {} mode (API version {})", live ? "LIVE" : "test",
                com.stripe.Stripe.API_VERSION);
        return StripeClient.builder()
                .setApiKey(key)
                .setMaxNetworkRetries(2)      // Stripe's client retries safely: it reuses the idempotency key
                .setConnectTimeout(10_000)
                .setReadTimeout(30_000)
                .build();
    }
}
