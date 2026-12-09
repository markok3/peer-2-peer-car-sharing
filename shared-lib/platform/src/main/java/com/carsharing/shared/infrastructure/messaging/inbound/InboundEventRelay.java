package com.carsharing.shared.infrastructure.messaging.inbound;

import com.carsharing.shared.infrastructure.messaging.EventHeaders;
import com.carsharing.shared.infrastructure.messaging.ExternalizedEventTypes;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Brings other deployables' events back in (migration step 3, D9). For every record of {@code app.events.inbound.topics}:
 * <ol>
 *   <li>the event type comes from the {@code event-type} header (the record's simple name, the same names as the
 *       externalized events); an unknown type is logged and skipped (tolerant reader);</li>
 *   <li>in one database transaction the {@code event-id} goes into {@code messaging_inbox} (its primary key: a record
 *       seen before is skipped) and the event is published in-process; the event publication registry stores one entry
 *       per in-process listener in that same transaction, so the listeners keep their usual retries;</li>
 *   <li>after the commit the offset is acknowledged. A crash before it means the record comes again and the inbox drops
 *       it.</li>
 * </ol>
 * The in-process listeners are exactly the ones the monolith has: they cannot tell whether an event came from their own
 * deployable or from Kafka.
 */
public class InboundEventRelay {

    private static final Logger log = LoggerFactory.getLogger(InboundEventRelay.class);

    private static final String RECEIVE = """
            INSERT INTO public.messaging_inbox (event_id, event_type, topic, kafka_partition, kafka_offset)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (event_id) DO NOTHING
            """;

    private final ExternalizedEventTypes types;
    private final JsonMapper jsonMapper;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher publisher;
    private final List<String> topics;
    private final String groupId;

    InboundEventRelay(ExternalizedEventTypes types, JsonMapper jsonMapper, JdbcTemplate jdbc,
                      TransactionTemplate transaction, ApplicationEventPublisher publisher, List<String> topics,
                      String groupId) {
        this.types = types;
        this.jsonMapper = jsonMapper;
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.publisher = publisher;
        this.topics = List.copyOf(topics);
        this.groupId = groupId;
    }

    public String[] topics() {
        return topics.toArray(String[]::new);
    }

    public String groupId() {
        return groupId;
    }

    @KafkaListener(id = "inbound-events", topics = "#{__listener.topics()}", groupId = "#{__listener.groupId()}",
            containerFactory = InboundEventsConfig.CONTAINER_FACTORY)
    public void relay(ConsumerRecord<String, byte[]> record, Acknowledgment acknowledgment) {
        Optional<String> typeName = header(record, EventHeaders.EVENT_TYPE);
        Class<?> type = typeName.map(types.typesByName()::get).orElse(null);
        if (Objects.isNull(type)) {
            log.warn("Skipped a record of unknown type {} on {} at {}-{}", typeName.orElse("(none)"), record.topic(),
                    record.partition(), record.offset());
            acknowledgment.acknowledge();
            return;
        }
        UUID eventId = header(record, EventHeaders.EVENT_ID).map(InboundEventRelay::uuid)
                .orElseThrow(() -> new UnreadableEventException("No event-id on " + where(record), null));
        Object event = read(record, type);
        transaction.executeWithoutResult(status -> {
            int received = jdbc.update(RECEIVE, eventId, type.getSimpleName(), record.topic(), record.partition(),
                    record.offset());
            if (received == 0) {
                log.debug("Skipped {} {}: received before", type.getSimpleName(), eventId);
                return;
            }
            publisher.publishEvent(event);
        });
        acknowledgment.acknowledge();
    }

    private Object read(ConsumerRecord<String, byte[]> record, Class<?> type) {
        try {
            return jsonMapper.readValue(Objects.requireNonNullElse(record.value(), new byte[0]), type);
        } catch (JacksonException | IllegalArgumentException e) {
            // IllegalArgumentException: a value object's invariant (Guard) refused what the body says
            throw new UnreadableEventException("Cannot read " + type.getSimpleName() + " on " + where(record), e);
        }
    }

    private static UUID uuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new UnreadableEventException("Bad event-id " + value, e);
        }
    }

    private static Optional<String> header(ConsumerRecord<?, ?> record, String name) {
        return Optional.ofNullable(record.headers().lastHeader(name))
                .map(Header::value)
                .map(value -> new String(value, StandardCharsets.UTF_8));
    }

    private static String where(ConsumerRecord<?, ?> record) {
        return record.topic() + " at " + record.partition() + "-" + record.offset();
    }
}
