package com.carsharing.listing.domain.enums;

import java.time.Duration;

/**
 * How much notice the host needs before a trip starts.
 */
public enum AdvanceNotice {
    ONE_HOUR(Duration.ofHours(1)),
    THREE_HOURS(Duration.ofHours(3)),
    SIX_HOURS(Duration.ofHours(6)),
    TWELVE_HOURS(Duration.ofHours(12)),
    ONE_DAY(Duration.ofDays(1)),
    TWO_DAYS(Duration.ofDays(2));

    private final Duration duration;

    AdvanceNotice(Duration duration) {
        this.duration = duration;
    }

    public Duration duration() {
        return duration;
    }
}
