package com.carsharing.claims.application.job;

import com.carsharing.claims.application.service.IClaimDeadlineService;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends claims the renter didn't answer within the answer window to our team ({@code app.claims.deadline-check},
 * every 15 minutes). Each claim in its own transaction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClaimDeadlineJob {

    private final IClaimDeadlineService deadlineService;
    private final Clock clock;

    @SchedulerLock(name = "claims.ClaimDeadlineJob", lockAtMostFor = "PT30M")
    @Scheduled(fixedDelayString = "${app.claims.deadline-check:PT15M}")
    public void sendUnansweredToReview() {
        Instant now = clock.instant();
        deadlineService.unanswered(now).forEach(id -> {
            try {
                deadlineService.answerWindowPassed(id, now);
            } catch (RuntimeException e) {
                log.warn("Could not send claim {} to review; trying again next run", id, e);
            }
        });
    }
}
