package com.carsharing.shared.infrastructure.messaging;

import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.TargetEventPublication;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends again the events Kafka did not take. Each externalization is an entry of the event publication registry
 * (the outbox); while Kafka is down the send fails fast and the entry stays incomplete. Spring Modulith resends
 * incomplete entries only on restart, so this job does it every {@code app.event-topics.resend-every} for entries at
 * least {@code resend-after} old. It touches only the Kafka externalizer's entries: in-process listeners keep their
 * own retry rules. It also creates the topics if Kafka was down when the API started.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.modulith.events.externalization.enabled", havingValue = "true",
        matchIfMissing = true)
public class ExternalizationResendJob {

    private static final Logger log = LoggerFactory.getLogger(ExternalizationResendJob.class);

    /** The listener id Spring Modulith gives the Kafka externalizer's publications. */
    private static final String EXTERNALIZER = "EventExternalizerModuleListener";

    private final IncompleteEventPublications incompletePublications;
    private final KafkaAdmin kafkaAdmin;
    private final EventTopicsProperties properties;
    private final AtomicBoolean topicsReady = new AtomicBoolean(false);

    @SchedulerLock(name = "shared.ExternalizationResendJob", lockAtMostFor = "PT5M")
    @Scheduled(initialDelayString = "${app.event-topics.resend-every:PT1M}",
            fixedDelayString = "${app.event-topics.resend-every:PT1M}")
    public void resendToKafka() {
        if (!topicsReady.get()) {
            if (!kafkaAdmin.initialize()) {
                log.debug("Kafka is not reachable; events stay in the outbox until it is");
                return;
            }
            topicsReady.set(true);
        }
        incompletePublications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(properties.resendAfter())
                .withFilter(ExternalizationResendJob::isKafkaExternalization));
    }

    private static boolean isKafkaExternalization(EventPublication publication) {
        return publication instanceof TargetEventPublication target
                && target.getTargetIdentifier().getValue().contains(EXTERNALIZER);
    }
}
