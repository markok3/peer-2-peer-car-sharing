package com.carsharing.claims.application.config;

import com.carsharing.claims.domain.model.ClaimRules;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.claims.*} (see application.yml).
 *
 * @param filingWindow  how long after the return day ends a host may file a claim (Turo: 24 hours; we give 72)
 * @param answerWindow  how long the renter has to accept or dispute it (Airbnb: 24 hours; we give 48)
 * @param deadlineCheck how often claims whose answer window passed are sent to review
 * @param currency      the currency claims are made in (the settlement currency, like Payments')
 * @param zone          the time zone trip days are counted in; the same as Booking's
 */
@ConfigurationProperties("app.claims")
public record ClaimProperties(
        @DefaultValue("PT72H") Duration filingWindow,
        @DefaultValue("PT48H") Duration answerWindow,
        @DefaultValue("PT15M") Duration deadlineCheck,
        @DefaultValue("EUR") String currency,
        @DefaultValue("Europe/Skopje") ZoneId zone
) {

    public ClaimRules rules() {
        return new ClaimRules(filingWindow, answerWindow, zone);
    }
}
