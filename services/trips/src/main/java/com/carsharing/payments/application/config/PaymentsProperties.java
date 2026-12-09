package com.carsharing.payments.application.config;

import com.carsharing.payments.domain.model.ClaimCollectionPolicy;
import java.math.BigDecimal;
import java.time.Duration;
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
 * @param claimCollection    how unpaid damage claims are collected (claims v3); the defaults are
 *                           {@link ClaimCollectionPolicy#V1}, shorter times only for trying it out locally
 * @param deposit            how security deposits are held and let go (security deposit v1)
 * @param mileage            charges for extra kilometres (extra mileage v1)
 */
@ConfigurationProperties("app.payments")
public record PaymentsProperties(
        @DefaultValue("fake") String gateway,
        @DefaultValue("false") boolean liveMode,
        @DefaultValue("EUR") String settlementCurrency,
        @DefaultValue("Europe/Skopje") ZoneId zone,
        @DefaultValue Stripe stripe,
        @DefaultValue("100") BigDecimal goodwillAgentLimit,
        @DefaultValue ClaimCollection claimCollection,
        @DefaultValue Deposit deposit,
        @DefaultValue Mileage mileage
) {

    /**
     * {@code app.payments.mileage.*} (extra mileage v1).
     *
     * @param disputeWindow how long after the charge was opened (the trip's end) the renter may dispute it
     */
    public record Mileage(@DefaultValue("14d") Duration disputeWindow) {
    }

    /** The collection policy in force: {@link ClaimCollectionPolicy#V1}'s terms with these times. */
    public ClaimCollectionPolicy claimCollectionPolicy() {
        return new ClaimCollectionPolicy(ClaimCollectionPolicy.V3.termsVersion(), claimCollection.remindAfter(),
                claimCollection.overdueAfter(), claimCollection.retryAfter(), claimCollection.maxAutoAttempts(),
                claimCollection.escalateAfter(), claimCollection.coverAfter());
    }

    /**
     * {@code app.payments.deposit.*} (security deposit v1).
     *
     * @param releaseAfter          how long after the return the deposit is let go unless the host filed a claim
     * @param renewBefore           how long before a hold runs out it is renewed (no claim) or its claim's money taken
     *                              (a claim is open)
     * @param extendedAuthorization ask the provider for an extended hold (up to 30 days for vehicle rental); only with
     *                              IC+ pricing at Stripe, so off by default
     */
    public record Deposit(
            @DefaultValue("24h") Duration releaseAfter,
            @DefaultValue("24h") Duration renewBefore,
            @DefaultValue("false") boolean extendedAuthorization
    ) {
    }

    /** {@code app.payments.claim-collection.*}: see {@link ClaimCollectionPolicy}. */
    public record ClaimCollection(
            @DefaultValue("5d") Duration remindAfter,
            @DefaultValue("7d") Duration overdueAfter,
            @DefaultValue("3d") Duration retryAfter,
            @DefaultValue("3") int maxAutoAttempts,
            @DefaultValue("14d") Duration escalateAfter,
            @DefaultValue("30d") Duration coverAfter
    ) {
    }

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
