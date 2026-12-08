package com.carsharing.inspections.application.config;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.inspections.*} (see application.yml).
 *
 * @param zone          the time zone the pick-up and return days are counted in; the same as Booking's
 * @param sameDayReturn development setting, the same as Booking's {@code app.booking.same-day-return}: the check-out
 *                      opens on the pick-up day, so a trip can be booked, started and ended on one day for testing
 */
@ConfigurationProperties("app.inspections")
public record InspectionProperties(@DefaultValue("Europe/Skopje") ZoneId zone,
                                   @DefaultValue("false") boolean sameDayReturn) {
}
