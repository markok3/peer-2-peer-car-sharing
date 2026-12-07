package com.carsharing.support.application.job;

import com.carsharing.support.application.service.ICaseHousekeepingService;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Every {@code app.support.housekeeping} (15 minutes): solves cases that waited for the requester too long
 * ({@code app.support.solve-pending-after}) and closes cases solved long enough ago
 * ({@code app.support.close-solved-after}). Each case in its own transaction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CaseHousekeepingJob {

    private final ICaseHousekeepingService housekeeping;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.support.housekeeping:PT15M}")
    public void run() {
        Instant now = clock.instant();
        housekeeping.waitingTooLong(now).forEach(id -> {
            try {
                housekeeping.solveUnanswered(id, now);
            } catch (RuntimeException e) {
                log.warn("Could not solve the unanswered support case {}; trying again next run", id, e);
            }
        });
        housekeeping.solvedLongAgo(now).forEach(id -> {
            try {
                housekeeping.close(id, now);
            } catch (RuntimeException e) {
                log.warn("Could not close the support case {}; trying again next run", id, e);
            }
        });
    }
}
