package com.carsharing.support.application.service;

import com.carsharing.support.domain.model.SupportCaseId;
import java.time.Instant;
import java.util.List;

/** The scheduled clean-up (used by the job only): solve cases nobody answered, close cases solved long ago. */
public interface ICaseHousekeepingService {

    List<SupportCaseId> waitingTooLong(Instant now);

    void solveUnanswered(SupportCaseId id, Instant now);

    List<SupportCaseId> solvedLongAgo(Instant now);

    void close(SupportCaseId id, Instant now);
}
