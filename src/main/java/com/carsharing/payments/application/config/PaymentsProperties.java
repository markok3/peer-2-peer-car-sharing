package com.carsharing.payments.application.config;

import java.math.BigDecimal;
import java.time.ZoneId;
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
 * @param zone               the time zone trip days are counted in (the same as Booking's, {@code BOOKING_ZONE}); the
 *                           refund policy counts from the start of the pick-up day in it
 * @param stripe             Stripe's keys (only for {@code gateway = stripe})
 * @param goodwillAgentLimit the most a support agent may give back as goodwill per trip, in the settlement currency
 *                           (support v6); above it, a supervisor
 */
@ConfigurationProperties("app.payments")
public record PaymentsProperties(
        @DefaultValue("fake") String gateway,
        @DefaultValue("false") boolean liveMode,
        @DefaultValue("EUR") String settlementCurrency,
        @DefaultValue("Europe/Skopje") ZoneId zone,
        @DefaultValue Stripe stripe,
        @DefaultValue("100") BigDecimal goodwillAgentLimit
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
