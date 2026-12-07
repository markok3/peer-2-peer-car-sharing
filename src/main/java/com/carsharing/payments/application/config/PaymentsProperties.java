package com.carsharing.payments.application.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.payments.*} (see application.yml). Secrets come only from environment variables (locally
 * {@code .env.local}, which Git ignores); application.yml has no values for them.
 *
 * @param gateway            {@code fake} (local development, no provider) or {@code stripe}
 * @param liveMode           must be {@code true} to start with a live provider key; never in development
 * @param settlementCurrency the only currency trips can be paid in for now (transfers to hosts come out of the
 *                           platform's balance in this currency)
 * @param stripe             Stripe's keys (only for {@code gateway = stripe})
 */
@ConfigurationProperties("app.payments")
public record PaymentsProperties(
        @DefaultValue("fake") String gateway,
        @DefaultValue("false") boolean liveMode,
        @DefaultValue("EUR") String settlementCurrency,
        @DefaultValue Stripe stripe
) {

    /**
     * @param secretKey     secret or (better) restricted key: {@code sk_test_...} / {@code rk_test_...}
     * @param webhookSecret signing secret of the payments webhook endpoint ({@code whsec_...})
     */
    public record Stripe(
            @DefaultValue("") String secretKey,
            @DefaultValue("") String webhookSecret
    ) {

        /** Never printed: the record's default toString would show the keys. */
        @Override
        public String toString() {
            return "Stripe[secretKey=***, webhookSecret=***]";
        }
    }
}
