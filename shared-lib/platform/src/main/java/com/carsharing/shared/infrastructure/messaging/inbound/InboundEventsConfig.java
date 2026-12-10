package com.carsharing.shared.infrastructure.messaging.inbound;

import com.carsharing.shared.infrastructure.messaging.EventsProperties;
import com.carsharing.shared.infrastructure.messaging.ExternalizedEventTypes;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.backoff.ExponentialBackOff;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The inbound relay's Kafka plumbing ({@code app.events.inbound.enabled=true}; off in the monolith, which owns every
 * module). Records are read as raw bytes with manual acknowledgement, one at a time per partition, from the earliest
 * offset for a new consumer group (a new service builds its local copies from the compacted contact topics).
 * <p>
 * Failures: a record that cannot be read ({@link UnreadableEventException}) is tried
 * {@code app.events.inbound.read-attempts} times, then copied to {@code <topic>.dlt} and skipped. Any other failure
 * (the database is down) is retried with a growing pause, without limit: the partition waits, so no event is lost or
 * taken out of order.
 */
@Configuration
@ConditionalOnProperty(name = "app.events.inbound.enabled", havingValue = "true")
public class InboundEventsConfig {

    static final String CONTAINER_FACTORY = "inboundEventsContainerFactory";
    static final String DEAD_LETTER_SUFFIX = ".dlt";

    private static final Logger log = LoggerFactory.getLogger(InboundEventsConfig.class);

    @Bean
    InboundEventRelay inboundEventRelay(ExternalizedEventTypes types, JsonMapper jsonMapper, JdbcTemplate jdbc,
                                        PlatformTransactionManager transactionManager,
                                        ApplicationEventPublisher publisher, EventsProperties properties,
                                        @Value("${spring.application.name}") String applicationName) {
        EventsProperties.Inbound inbound = properties.inbound();
        if (inbound.topics().isEmpty()) {
            throw new IllegalStateException("app.events.inbound.enabled=true needs app.events.inbound.topics");
        }
        String groupId = inbound.groupId().isBlank() ? "carsharing-" + applicationName : inbound.groupId();
        log.info("Inbound relay: group {} reads {}", groupId, inbound.topics());
        // Tolerant reader: a field added by a newer publisher is ignored (contract rule D6: fields are only added)
        JsonMapper reader = jsonMapper.rebuild()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
        return new InboundEventRelay(types, reader, jdbc, new TransactionTemplate(transactionManager), publisher,
                inbound.topics(), groupId);
    }

    @Bean(CONTAINER_FACTORY)
    ConcurrentKafkaListenerContainerFactory<String, byte[]> inboundEventsContainerFactory(
            KafkaProperties kafkaProperties, EventsProperties properties) {
        Map<String, Object> consumer = new HashMap<>(kafkaProperties.buildConsumerProperties());
        consumer.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumer.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class);
        consumer.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        consumer.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumer.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");

        ConcurrentKafkaListenerContainerFactory<String, byte[]> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(new DefaultKafkaConsumerFactory<>(consumer));
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        // A span per record, continuing the publisher's trace from the record's traceparent header (step 12 v8). This
        // factory is our own, so spring.kafka.listener.observation-enabled does not reach it.
        factory.getContainerProperties().setObservationEnabled(true);
        factory.setCommonErrorHandler(errorHandler(kafkaProperties, properties.inbound().readAttempts()));
        return factory;
    }

    /** {@code <topic>.dlt} for every inbound topic: auto-creation is off, so the dead letters need their topics. */
    @Bean
    KafkaAdmin.NewTopics inboundDeadLetterTopics(EventsProperties properties) {
        return new KafkaAdmin.NewTopics(properties.inbound().topics().stream()
                .map(topic -> TopicBuilder.name(topic + DEAD_LETTER_SUFFIX).partitions(1).build())
                .toArray(org.apache.kafka.clients.admin.NewTopic[]::new));
    }

    private static DefaultErrorHandler errorHandler(KafkaProperties kafkaProperties, int readAttempts) {
        Map<String, Object> producer = new HashMap<>(kafkaProperties.buildProducerProperties());
        producer.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producer.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class);
        KafkaTemplate<String, byte[]> deadLetters = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(producer));
        // The record goes to <topic>.dlt as it came (key, headers, body), plus Spring's exception headers
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(deadLetters,
                (record, exception) -> new TopicPartition(record.topic() + DEAD_LETTER_SUFFIX, -1));

        ExponentialBackOff untilItWorks = new ExponentialBackOff(Duration.ofSeconds(1).toMillis(), 2.0);
        untilItWorks.setMaxInterval(Duration.ofMinutes(1).toMillis());
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, untilItWorks);
        FixedBackOff unreadable = new FixedBackOff(Duration.ofSeconds(1).toMillis(), Math.max(0, readAttempts - 1));
        handler.setBackOffFunction((record, exception) -> isUnreadable(exception) ? unreadable : null);
        // With manual acknowledgement the offset of a record sent to the dead letter topic is committed only when
        // asked; otherwise it would come again after a restart and be dead-lettered twice
        handler.setCommitRecovered(true);
        return handler;
    }

    private static boolean isUnreadable(Throwable exception) {
        for (Throwable cause = exception; Objects.nonNull(cause); cause = cause.getCause()) {
            if (cause instanceof UnreadableEventException) {
                return true;
            }
        }
        return false;
    }
}
