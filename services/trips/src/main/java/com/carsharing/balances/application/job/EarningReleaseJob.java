package com.carsharing.balances.application.job;

import com.carsharing.balances.application.service.IHostEarningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Releases host earnings whose dispute window is over ({@code app.balances.release-check}, default every 15
 * minutes). Each earning on its own, so one failure does not stop the others.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EarningReleaseJob {

    private final IHostEarningService hostEarnings;

    @SchedulerLock(name = "balances.EarningReleaseJob", lockAtMostFor = "PT30M")
    @Scheduled(fixedDelayString = "${app.balances.release-check:PT15M}", initialDelayString = "PT1M")
    public void releaseDueEarnings() {
        hostEarnings.dueForRelease().forEach(id -> {
            try {
                hostEarnings.release(id);
            } catch (RuntimeException e) {
                log.warn("Could not release host earning {}; trying again next run", id, e);
            }
        });
    }
}
