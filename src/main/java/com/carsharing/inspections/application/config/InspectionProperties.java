package com.carsharing.inspections.application.config;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.inspections.*} (see application.yml).
 *
 * @param zone the time zone the pick-up and return days are counted in; the same as Booking's
 */
@ConfigurationProperties("app.inspections")
public record InspectionProperties(@DefaultValue("Europe/Skopje") ZoneId zone) {
}
