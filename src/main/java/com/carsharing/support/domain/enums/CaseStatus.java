package com.carsharing.support.domain.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Where a case stands (the helpdesk standard). NEW: nobody took it yet. OPEN: support is working on it. PENDING:
 * support waits for the requester. ON_HOLD: support waits for someone else (shown to the requester as open). SOLVED:
 * support gave an answer; the requester may still write, which reopens it. CLOSED: final, after a while solved.
 */
public enum CaseStatus {
    NEW,
    OPEN,
    PENDING,
    ON_HOLD,
    SOLVED,
    CLOSED;

    /** Not solved and not closed: still being handled. */
    public static final Set<CaseStatus> ACTIVE = EnumSet.of(NEW, OPEN, PENDING, ON_HOLD);

    public boolean isActive() {
        return ACTIVE.contains(this);
    }
}
