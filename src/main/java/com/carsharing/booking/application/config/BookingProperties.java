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
 * @param sameDayReturn          development setting: the car may come back on its pick-up day, so a trip can be booked,
 *                               started, checked out and ended on one day (the renter may end it from the pick-up
 *                               day, and may ask to return early on the pick-up day); off in production
 * @param paymentRequired        a booking needs an authorized payment hold from Payments; switch off only to book
 *                               without paying while developing
 * @param tripReminderHour       reminders of tomorrow's pick-ups and returns go out from this hour (0-23) on, local
 *                               time in {@code zone}
 */
@ConfigurationProperties("app.booking")
public record BookingProperties(
        @DefaultValue("Europe/Skopje") ZoneId zone,
        @DefaultValue("PT24H") Duration requestResponseWindow,
        @DefaultValue("false") boolean sameDayBooking,
        @DefaultValue("false") boolean sameDayReturn,
        @DefaultValue("true") boolean paymentRequired,
        @DefaultValue("10") int tripReminderHour
) {
}
