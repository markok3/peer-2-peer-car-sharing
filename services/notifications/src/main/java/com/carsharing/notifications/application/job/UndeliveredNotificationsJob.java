package com.carsharing.notifications.application.job;

import com.carsharing.notifications.application.config.NotificationProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.TargetEventPublication;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends again the notifications whose listener failed with a transient error: the provider was down, or the recipient
 * was not copied yet (migration step 0b: Notifications reads its own contact copies, filled from events that may
 * arrive after the message). Each attempt is an entry of the event publication registry, so nothing is lost while it
 * waits. Spring Modulith resubmits failed entries only on restart, so this job does it every
 * {@code app.notifications.retry.every}, only for Notifications' own listeners, with a growing pause between attempts
 * (15 s, 30 s, 1 min ... by default, at most {@code max-backoff}). After {@code max-attempts} the entry is parked: it
 * stays incomplete (status FAILED) in {@code event_publication}, where it can be inspected and resubmitted by hand.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UndeliveredNotificationsJob {

    /** Listener ids are the listener method's full name: Notifications' all start with this. */
    private static final String NOTIFICATIONS_LISTENERS = "com.carsharing.notifications.";

    private final IncompleteEventPublications incompletePublications;
    private final NotificationProperties properties;
    private final Clock clock;

    @SchedulerLock(name = "notifications.UndeliveredNotificationsJob", lockAtMostFor = "PT5M")
    @Scheduled(initialDelayString = "${app.notifications.retry.every:PT15S}",
            fixedDelayString = "${app.notifications.retry.every:PT15S}")
    public void sendAgain() {
        Instant now = clock.instant();
        incompletePublications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(properties.retry().every())
                .withFilter(publication -> isNotification(publication) && isDue(publication, now)));
    }

    private static boolean isNotification(EventPublication publication) {
        return publication instanceof TargetEventPublication target
                && target.getTargetIdentifier().getValue().startsWith(NOTIFICATIONS_LISTENERS);
    }

    private boolean isDue(EventPublication publication, Instant now) {
        int attempts = publication.getCompletionAttempts();
        if (attempts >= properties.retry().maxAttempts()) {
            return false;
        }
        if (attempts == properties.retry().maxAttempts() - 1) {
            log.warn("Notification {} gets its last attempt; if it fails it stays parked in event_publication",
                    publication.getIdentifier());
        }
        Duration pause = properties.retry().every().multipliedBy(1L << Math.min(Math.max(attempts - 1, 0), 16));
        if (pause.compareTo(properties.retry().maxBackoff()) > 0) {
            pause = properties.retry().maxBackoff();
        }
        return !publication.getLastPublicationDate().plus(pause).isAfter(now);
    }
}
