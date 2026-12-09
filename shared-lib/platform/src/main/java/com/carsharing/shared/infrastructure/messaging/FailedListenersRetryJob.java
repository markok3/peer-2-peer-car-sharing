package com.carsharing.shared.infrastructure.messaging;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends failed listener entries again (migration step 6, {@code app.events.retry}). A listener fails on purpose when
 * what it needs has not arrived yet (Balances' refund before its earning), or at commit when two events of one
 * aggregate race (a stale {@code PROCESSING} entry counts as failed after
 * {@code spring.modulith.events.staleness.processing}). Spring Modulith resubmits failed entries only on restart; this
 * job does it with a pause that doubles with every attempt and parks an entry as FAILED after {@code maxAttempts}.
 * Listeners must be idempotent (CONVENTIONS.md section 9), so a resubmission is always safe.
 * <p>
 * Only this deployable's own listeners ({@code com.carsharing.*}), never the Kafka externalizer (that is
 * {@link ExternalizationResendJob}'s) and never Notifications' listeners (its own {@code UndeliveredNotificationsJob}).
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.retry.enabled", havingValue = "true")
public class FailedListenersRetryJob {

    private static final Logger log = LoggerFactory.getLogger(FailedListenersRetryJob.class);

    private static final String LISTENERS = "com.carsharing.";
    private static final String NOTIFICATIONS_LISTENERS = "com.carsharing.notifications.";

    private final IncompleteEventPublications incompletePublications;
    private final EventsProperties properties;
    private final Clock clock;

    @SchedulerLock(name = "shared.FailedListenersRetryJob", lockAtMostFor = "PT5M")
    @Scheduled(initialDelayString = "${app.events.retry.every:PT15S}",
            fixedDelayString = "${app.events.retry.every:PT15S}")
    public void sendAgain() {
        Instant now = clock.instant();
        EventsProperties.Retry retry = properties.retry();
        incompletePublications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(retry.every())
                .withFilter(publication -> isOwnListener(publication) && isDue(publication, retry, now)));
    }

    private static boolean isOwnListener(EventPublication publication) {
        if (!(publication instanceof TargetEventPublication target)) {
            return false;
        }
        String listener = target.getTargetIdentifier().getValue();
        return listener.startsWith(LISTENERS) && !listener.startsWith(NOTIFICATIONS_LISTENERS);
    }

    private static boolean isDue(EventPublication publication, EventsProperties.Retry retry, Instant now) {
        int attempts = publication.getCompletionAttempts();
        if (attempts >= retry.maxAttempts()) {
            return false;
        }
        if (attempts == retry.maxAttempts() - 1) {
            log.warn("Event publication {} gets its last attempt; if it fails it stays FAILED in event_publication",
                    publication.getIdentifier());
        }
        Duration pause = retry.every().multipliedBy(1L << Math.min(Math.max(attempts - 1, 0), 16));
        if (pause.compareTo(retry.maxBackoff()) > 0) {
            pause = retry.maxBackoff();
        }
        return !publication.getLastPublicationDate().plus(pause).isAfter(now);
    }
}
