package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import java.time.Duration;

/** How soon support answers a case of one priority: the first reply, and every reply after a requester's message. */
public record SlaTargets(Duration firstReply, Duration nextReply) {

    public SlaTargets {
        Guard.notNull(firstReply, "firstReply");
        Guard.notNull(nextReply, "nextReply");
        Guard.isTrue(firstReply.isPositive() && nextReply.isPositive(), "Reply targets must be positive");
    }
}
