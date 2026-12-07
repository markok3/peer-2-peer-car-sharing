package com.carsharing.booking.application.config;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.booking.*} (see application.yml).
 *
 * @param zone                   the time zone trip days, notice and response deadlines are counted in
 * @param requestResponseWindow  how long a host has to answer a booking request (capped at the trip's first day)
 * @param sameDayBooking         development setting: ignore the hosts' notice so trips can start today; off in
 *                               production
 */
@ConfigurationProperties("app.booking")
public record BookingProperties(
        @DefaultValue("Europe/Skopje") ZoneId zone,
        @DefaultValue("PT24H") Duration requestResponseWindow,
        @DefaultValue("false") boolean sameDayBooking
) {
}
