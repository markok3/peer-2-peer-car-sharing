package com.carsharing.support.application.config;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.support.*} (see application.yml).
 *
 * @param sla               support's reply targets per priority, calendar time
 * @param closeSolvedAfter  a solved case is closed for good after this long (the requester can no longer reopen it)
 * @param solvePendingAfter a case waiting for the requester is solved after this long without an answer
 * @param zone              the zone "today" and "tomorrow" are counted in for priorities; the same as Booking's
 * @param pageSize          entries per thread page
 * @param maxPageSize       the most entries a page may ask for
 * @param queueLimit        the most cases a staff queue shows
 */
@ConfigurationProperties("app.support")
public record SupportProperties(
        @DefaultValue Sla sla,
        @DefaultValue("P7D") Duration closeSolvedAfter,
        @DefaultValue("P10D") Duration solvePendingAfter,
        @DefaultValue("Europe/Skopje") ZoneId zone,
        @DefaultValue("30") int pageSize,
        @DefaultValue("100") int maxPageSize,
        @DefaultValue("200") int queueLimit
) {

    /** First reply and next reply per priority. */
    public record Sla(
            @DefaultValue("PT15M") Duration urgentFirstReply,
            @DefaultValue("PT30M") Duration urgentNextReply,
            @DefaultValue("PT2H") Duration highFirstReply,
            @DefaultValue("PT4H") Duration highNextReply,
            @DefaultValue("PT8H") Duration normalFirstReply,
            @DefaultValue("PT8H") Duration normalNextReply,
            @DefaultValue("PT24H") Duration lowFirstReply,
            @DefaultValue("PT24H") Duration lowNextReply
    ) {
    }
}
