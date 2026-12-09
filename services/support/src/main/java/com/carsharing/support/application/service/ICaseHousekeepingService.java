package com.carsharing.support.application.service;

import com.carsharing.support.domain.model.SupportCaseId;
import java.time.Instant;
import java.util.List;

/**
 * The scheduled housekeeping (used by the job only): raise trip cases' priority as the trip day nears, report late
 * replies, solve cases nobody answered, close cases solved long ago. One case per call, each in its own transaction.
 */
public interface ICaseHousekeepingService {

    /** Handled cases about a trip that runs or starts today or tomorrow, whose priority may have to go up. */
    List<SupportCaseId> tripCasesToRecheck(Instant now);

    /** Applies the trip-day priority rule again, with the trip as Booking reports it now. */
    void recheckTripPriority(SupportCaseId id, Instant now);

    /** Urgent and high cases whose reply is late and not yet reported. */
    List<SupportCaseId> overdue(Instant now);

    void reportOverdue(SupportCaseId id, Instant now);

    List<SupportCaseId> waitingTooLong(Instant now);

    void solveUnanswered(SupportCaseId id, Instant now);

    List<SupportCaseId> solvedLongAgo(Instant now);

    void close(SupportCaseId id, Instant now);
}
