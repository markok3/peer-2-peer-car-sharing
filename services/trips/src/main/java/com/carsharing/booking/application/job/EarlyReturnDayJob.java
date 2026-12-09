package com.carsharing.booking.application.job;

import com.carsharing.booking.application.config.BookingProperties;
import com.carsharing.booking.application.service.IEarlyReturnDayService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Once an early return's day is over (in {@code app.booking.zone}) and the trip is still under way, closes it: an
 * unanswered request lapses, an accepted one is missed (nothing refunded, the booked return day stands). Runs every
 * 15 minutes ({@code app.booking.early-return-check}); each booking in its own transaction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EarlyReturnDayJob {

    private final IEarlyReturnDayService earlyReturnDays;
    private final BookingProperties properties;
    private final Clock clock;

    @SchedulerLock(name = "booking.EarlyReturnDayJob", lockAtMostFor = "PT30M")
    @Scheduled(fixedDelayString = "${app.booking.early-return-check:PT15M}")
    public void closePassedEarlyReturns() {
        Instant now = clock.instant();
        LocalDate today = now.atZone(properties.zone()).toLocalDate();
        earlyReturnDays.passedDays(today).forEach(id -> {
            try {
                earlyReturnDays.dayPassed(id, today, now);
            } catch (RuntimeException e) {
                log.warn("Could not close the early return of booking {}; trying again next run", id, e);
            }
        });
    }
}
