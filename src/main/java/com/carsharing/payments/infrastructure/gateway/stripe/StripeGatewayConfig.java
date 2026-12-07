package com.carsharing.payments.infrastructure.gateway.stripe;

import com.carsharing.payments.application.config.PaymentsProperties;
import com.stripe.StripeClient;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The Stripe client of Payments ({@code app.payments.gateway=stripe}). Refuses to start without the keys, with keys
 * that don't look like Stripe's, and with a live key unless {@code app.payments.live-mode=true}, so a live key can
 * never be used by accident while developing. The keys are never logged.
 */
@Configuration
@ConditionalOnProperty(name = "app.payments.gateway", havingValue = "stripe")
public class StripeGatewayConfig {

    private static final Logger log = LoggerFactory.getLogger(StripeGatewayConfig.class);

    @Bean
    StripeClient paymentsStripeClient(PaymentsProperties properties) {
        String key = properties.stripe().secretKey();
        requireKey(key, properties.liveMode());
        String webhookSecret = properties.stripe().webhookSecret();
        if (Objects.isNull(webhookSecret) || !webhookSecret.startsWith("whsec_")) {
            throw new IllegalStateException("STRIPE_WEBHOOK_SECRET is missing or is not a webhook signing secret "
                    + "(whsec_...). Locally it is printed by `stripe listen`.");
        }
        log.info("Payments use Stripe in {} mode (API version {})", isLive(key) ? "LIVE" : "test",
                com.stripe.Stripe.API_VERSION);
        return StripeClient.builder()
                .setApiKey(key)
                .setMaxNetworkRetries(2)      // Stripe's client retries safely: it reuses the idempotency key
                .setConnectTimeout(10_000)
                .setReadTimeout(30_000)
                .build();
    }

    /** The key must be a Stripe test key, or a live key only when live mode is on. */
    static void requireKey(String key, boolean liveModeAllowed) {
        if (Objects.isNull(key) || key.isBlank()) {
            throw new IllegalStateException("STRIPE_SECRET_KEY is missing. Put it in .env.local (never in Git) "
                    + "or set app.payments.gateway=fake.");
        }
        boolean test = key.startsWith("sk_test_") || key.startsWith("rk_test_");
        if (!test && !isLive(key)) {
            throw new IllegalStateException("STRIPE_SECRET_KEY is not a Stripe secret or restricted key.");
        }
        if (isLive(key) && !liveModeAllowed) {
            throw new IllegalStateException("STRIPE_SECRET_KEY is a LIVE key. Use a test key (sk_test_/rk_test_), "
                    + "or set app.payments.live-mode=true in production only.");
        }
    }

    private static boolean isLive(String key) {
        return key.startsWith("sk_live_") || key.startsWith("rk_live_");
    }
}
