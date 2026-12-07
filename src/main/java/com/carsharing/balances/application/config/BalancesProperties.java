package com.carsharing.balances.application.config;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.balances.*} (see application.yml). Secrets come only from environment variables (locally
 * {@code .env.local}, which Git ignores); application.yml has no values for them.
 *
 * @param zone          the time zone of the jobs' schedules and of the host's months (earnings history)
 * @param releaseAfter  the dispute window: a host's earning is released this long after the trip ended or was
 *                      cancelled (payments plan v3, section 4.3)
 * @param currency      the currency balances are shown in when a host has none yet (Payments' settlement currency)
 * @param gateway       {@code fake} (local development, no provider) or {@code stripe}
 * @param liveMode      must be {@code true} to start with a live provider key; never in development
 * @param payoutCountry the country hosts' payout accounts are opened in (two letters); required with
 *                      {@code gateway = stripe}, which needs it when an account is opened
 * @param stripe        Stripe's keys (only for {@code gateway = stripe})
 */
@ConfigurationProperties("app.balances")
public record BalancesProperties(
        @DefaultValue("Europe/Skopje") ZoneId zone,
        @DefaultValue("P3D") Duration releaseAfter,
        @DefaultValue("EUR") String currency,
        @DefaultValue("fake") String gateway,
        @DefaultValue("false") boolean liveMode,
        @DefaultValue("") String payoutCountry,
        @DefaultValue Stripe stripe
) {

    /**
     * @param secretKey             the same secret or restricted key as Payments' ({@code STRIPE_SECRET_KEY})
     * @param accountsWebhookSecret signing secret of the payout accounts webhook endpoint (thin events,
     *                              {@code whsec_...})
     */
    public record Stripe(
            @DefaultValue("") String secretKey,
            @DefaultValue("") String accountsWebhookSecret
    ) {

        /** Never printed: the record's default toString would show the keys. */
        @Override
        public String toString() {
            return "Stripe[secretKey=***, accountsWebhookSecret=***]";
        }
    }
}
