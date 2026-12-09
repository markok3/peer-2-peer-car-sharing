package com.carsharing.shared.infrastructure.messaging;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.support.converter.ByteArrayJacksonJsonMessageConverter;
import org.springframework.kafka.support.mapping.DefaultJacksonJavaTypeMapper;
import org.springframework.modulith.events.EventExternalizationConfiguration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Microservices step 0 (docs/architecture/kafka-step0-v1.md): Spring Modulith mirrors every event type annotated
 * {@code @Externalized("<topic>::#{<aggregate id>()}")} to Kafka. The externalizer is one more listener of the event
 * publication registry, so the send is recorded with the business transaction (the outbox) and in-process listeners
 * never wait for Kafka. This class only adds the technical parts of the contract: the headers, the JSON body and the
 * topics. Which events go where is decided next to each event, in its module's {@code events} package.
 */
@Configuration
@EnableConfigurationProperties(EventTopicsProperties.class)
@ConditionalOnProperty(name = "spring.modulith.events.externalization.enabled", havingValue = "true",
        matchIfMissing = true)
public class EventExternalizationConfig {

    private static final Logger log = LoggerFactory.getLogger(EventExternalizationConfig.class);

    /**
     * Spring Modulith's default selection (events in the application's packages annotated {@code @Externalized},
     * routed by the annotation) plus the {@link EventHeaders}, narrowed to the events of the modules this deployable
     * owns ({@code app.events.owned-modules}, migration step 3). Replaces Modulith's own default bean.
     */
    @Bean
    EventExternalizationConfiguration eventExternalizationConfiguration(BeanFactory beanFactory,
                                                                        OwnedModules ownedModules,
                                                                        ExternalizedEventTypes types) {
        List<String> topics = types.topicsOf(ownedModules);
        log.info("Events of {} are externalized to {} Kafka topics: {}", ownedModules, topics.size(), topics);
        return new OwnedEventsExternalization(
                EventExternalizationConfiguration.defaults(AutoConfigurationPackages.get(beanFactory))
                        .headers(EventExternalizationConfig::headersOf)
                        .build(),
                ownedModules);
    }

    /**
     * The JSON body. Uses the application's mapper (ISO dates, UUIDs as strings) with the contract's own mix-ins, so
     * a helper method of a value object never becomes a field other services start to rely on. Spring's type header
     * {@code __TypeId__} carries the contract name ({@code BookingConfirmed}) instead of the Java class, so no package
     * name leaks into the contract. Replaces Modulith's default converter; the value serializer stays its
     * {@code ByteArraySerializer}, the key serializer Kafka's {@code StringSerializer}.
     */
    @Bean
    ByteArrayJacksonJsonMessageConverter eventContractMessageConverter(JsonMapper jsonMapper,
                                                                       ExternalizedEventTypes types) {
        JsonMapper contractMapper = jsonMapper.rebuild()
                .addMixIn(Money.class, MoneyContract.class)
                .build();
        DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
        typeMapper.setIdClassMapping(types.typesByName());
        ByteArrayJacksonJsonMessageConverter converter = new ByteArrayJacksonJsonMessageConverter(contractMapper);
        converter.setTypeMapper(typeMapper);
        return converter;
    }

    /**
     * One topic per {@code @Externalized} target. Created at startup when Kafka is up, otherwise by
     * {@link ExternalizationResendJob} later.
     */
    @Bean
    KafkaAdmin.NewTopics externalizedEventTopics(ExternalizedEventTypes types, OwnedModules ownedModules,
                                                 EventTopicsProperties properties) {
        return new KafkaAdmin.NewTopics(types.topicsOf(ownedModules).stream()
                .map(name -> topic(name, properties))
                .toArray(NewTopic[]::new));
    }

    static NewTopic topic(String name, EventTopicsProperties properties) {
        TopicBuilder builder = TopicBuilder.name(name)
                .partitions(properties.partitions())
                .replicas(properties.replicationFactor());
        if (properties.shortRetentionTopics().contains(name)) {
            builder.config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(properties.shortRetention().toMillis()));
        }
        if (properties.compactedTopics().contains(name)) {
            // Kafka keeps at least the latest record of every key for good; older ones are cleaned up
            builder.compact();
        }
        return builder.build();
    }

    private static Map<String, Object> headersOf(Object event) {
        Map<String, Object> headers = new HashMap<>();
        // byte[] values are copied as they are; any other value would be written as JSON (a quoted string)
        headers.put(EventHeaders.EVENT_TYPE, event.getClass().getSimpleName().getBytes(StandardCharsets.UTF_8));
        if (event instanceof DomainEvent domainEvent) {
            headers.put(EventHeaders.EVENT_ID, domainEvent.eventId().toString().getBytes(StandardCharsets.UTF_8));
        }
        return headers;
    }

    /** Money on the wire is {@code {"amount": 45.00, "currency": "EUR"}}: its record components and nothing else. */
    abstract static class MoneyContract {

        @JsonIgnore
        abstract boolean isPositive();
    }
}
