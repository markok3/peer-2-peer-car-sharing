package com.carsharing.reviews.application.config;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.reviews.*} (see application.yml).
 *
 * @param period      how long after a trip ends both sides may review it (Airbnb: 14 days, Turo: 10)
 * @param periodCheck how often ended review periods are closed and their reviews published
 * @param zone        the time zone trip days are counted in; the same as Booking's
 */
@ConfigurationProperties("app.reviews")
public record ReviewProperties(
        @DefaultValue("P14D") Duration period,
        @DefaultValue("PT15M") Duration periodCheck,
        @DefaultValue("Europe/Skopje") ZoneId zone
) {
}
