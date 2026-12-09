package com.carsharing.reviews.application.job;

import com.carsharing.reviews.application.service.IReviewPeriodService;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Closes review periods that have ended ({@code app.reviews.period-check}, every 15 minutes) and publishes what was
 * written, so a review whose counterpart never wrote one still appears. Each period in its own transaction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewPeriodJob {

    private final IReviewPeriodService periodService;
    private final Clock clock;

    @SchedulerLock(name = "reviews.ReviewPeriodJob", lockAtMostFor = "PT30M")
    @Scheduled(fixedDelayString = "${app.reviews.period-check:PT15M}")
    public void closeEndedPeriods() {
        Instant now = clock.instant();
        periodService.endedPeriods(now).forEach(id -> {
            try {
                periodService.closePeriod(id, now);
            } catch (RuntimeException e) {
                log.warn("Could not close the review period of trip {}; trying again next run", id, e);
            }
        });
    }
}
