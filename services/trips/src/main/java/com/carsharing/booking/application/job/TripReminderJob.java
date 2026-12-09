package com.carsharing.booking.application.job;

import com.carsharing.booking.application.config.BookingProperties;
import com.carsharing.booking.application.service.ITripReminderService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reminds renters and hosts the day before a pick-up and the day before a return (Notifications emails and texts
 * them). Runs every 15 minutes ({@code app.booking.trip-reminder-check}) but issues reminders only from
 * {@code app.booking.trip-reminder-hour} (local time in {@code app.booking.zone}), so nobody gets a text at night;
 * a booking made later that day is reminded on the next run. Each booking in its own transaction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TripReminderJob {

    private final ITripReminderService reminderService;
    private final BookingProperties properties;
    private final Clock clock;

    @SchedulerLock(name = "booking.TripReminderJob", lockAtMostFor = "PT30M")
    @Scheduled(fixedDelayString = "${app.booking.trip-reminder-check:PT15M}")
    public void remindOfTomorrowsTrips() {
        Instant now = clock.instant();
        ZonedDateTime local = now.atZone(properties.zone());
        if (local.getHour() < properties.tripReminderHour()) {
            return;
        }
        LocalDate today = local.toLocalDate();
        reminderService.pickUpsDue(today).forEach(id -> {
            try {
                reminderService.remindOfPickUp(id, today, now);
            } catch (RuntimeException e) {
                log.warn("Could not issue the pick-up reminder of booking {}; trying again next run", id, e);
            }
        });
        reminderService.returnsDue(today).forEach(id -> {
            try {
                reminderService.remindOfReturn(id, today, now);
            } catch (RuntimeException e) {
                log.warn("Could not issue the return reminder of booking {}; trying again next run", id, e);
            }
        });
    }
}
