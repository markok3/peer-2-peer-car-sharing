package com.carsharing.booking.application.job;

import com.carsharing.booking.application.service.IBookingRequestService;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Expires requests the host did not answer in time, every minute ({@code app.booking.request-expiry-check}).
 * Each request in its own transaction, so one failure does not stop the others.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BookingRequestExpiryJob {

    private final IBookingRequestService requestService;
    private final Clock clock;

    @SchedulerLock(name = "booking.BookingRequestExpiryJob", lockAtMostFor = "PT10M")
    @Scheduled(fixedDelayString = "${app.booking.request-expiry-check:PT1M}")
    public void expireOverdueRequests() {
        Instant now = clock.instant();
        requestService.overdueRequests(now).forEach(id -> {
            try {
                requestService.expire(id, now);
            } catch (RuntimeException e) {
                log.warn("Could not expire booking request {}; trying again next run", id, e);
            }
        });
    }
}
