package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.support.domain.enums.CasePriority;
import java.time.Duration;
import java.time.Instant;

/**
 * Support's reply targets per priority (service level agreement), in calendar time. A case's reply is due
 * {@link #replyDue} after the requester started waiting: the first-reply target until support has answered once,
 * the next-reply target after that.
 */
public record SlaPolicy(SlaTargets urgent, SlaTargets high, SlaTargets normal, SlaTargets low) {

    public SlaPolicy {
        Guard.notNull(urgent, "urgent");
        Guard.notNull(high, "high");
        Guard.notNull(normal, "normal");
        Guard.notNull(low, "low");
    }

    public SlaTargets targetsFor(CasePriority priority) {
        return switch (priority) {
            case URGENT -> urgent;
            case HIGH -> high;
            case NORMAL -> normal;
            case LOW -> low;
        };
    }

    /** When support's reply is due for a requester waiting since {@code waitingSince}. */
    public Instant replyDue(CasePriority priority, Instant waitingSince, boolean answeredBefore) {
        SlaTargets targets = targetsFor(priority);
        Duration within = answeredBefore ? targets.nextReply() : targets.firstReply();
        return waitingSince.plus(within);
    }
}
