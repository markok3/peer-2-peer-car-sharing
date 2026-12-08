package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.Guard;
import java.time.Duration;
import java.time.ZoneId;

/**
 * The claim windows (plan section 6): how long after the return day ends a host may file a claim, how long the renter
 * has to answer it, and the zone trip days are counted in (Booking's).
 */
public record ClaimRules(Duration filingWindow, Duration answerWindow, ZoneId zone) {

    public ClaimRules {
        Guard.notNull(filingWindow, "filingWindow");
        Guard.notNull(answerWindow, "answerWindow");
        Guard.notNull(zone, "zone");
        Guard.isTrue(filingWindow.isPositive() && answerWindow.isPositive(), "claim windows must be positive");
    }
}
