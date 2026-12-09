package com.carsharing.shared.infrastructure.messaging;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.event-topics.*} (see application.yml): how the API creates the Kafka topics its {@code @Externalized}
 * events go to, and how it sends again what Kafka did not take (docs/architecture/kafka-step0-v1.md).
 *
 * @param partitions            partitions of every topic; events of one aggregate share a key, so they stay in order
 * @param replicationFactor     copies of every partition (1 locally: one broker)
 * @param shortRetention        how long the topics in {@code shortRetentionTopics} keep their records
 * @param shortRetentionTopics  topics that carry a secret that is useless after a day (email change links)
 * @param compactedTopics       topics that keep only the latest record per key, for good (log compaction): the contact
 *                              snapshots of migration step 0b, which a new consumer reads from the start
 * @param resendEvery           how often events Kafka did not take are sent again
 * @param resendAfter           how old a failed or unfinished send must be before it is sent again
 */
@ConfigurationProperties("app.event-topics")
public record EventTopicsProperties(
        @DefaultValue("3") int partitions,
        @DefaultValue("1") short replicationFactor,
        @DefaultValue("P1D") Duration shortRetention,
        @DefaultValue List<String> shortRetentionTopics,
        @DefaultValue List<String> compactedTopics,
        @DefaultValue("PT1M") Duration resendEvery,
        @DefaultValue("PT1M") Duration resendAfter
) {
}
