package com.carsharing.shared.infrastructure.messaging;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.events.*} (migration step 3, docs/architecture/migration-step-3-platform-plumbing-v1.md): which modules'
 * events this deployable publishes to Kafka, and which topics it reads back in.
 *
 * @param ownedModules the modules that live in this deployable ({@code media}, {@code notifications}, ...). Only their
 *                     events are sent to Kafka and only their topics are created; an event of another module that the
 *                     inbound relay republishes in-process is never sent again (no echo). Empty: every module (the
 *                     monolith with all modules)
 * @param inbound      the inbound relay: other deployables' events read from Kafka and published in-process
 */
@ConfigurationProperties("app.events")
public record EventsProperties(
        @DefaultValue List<String> ownedModules,
        @DefaultValue Inbound inbound
) {

    /**
     * @param enabled     off by default: the monolith owns every module and reads nothing back
     * @param topics      the topics of other deployables' events that this deployable's modules listen to
     * @param groupId     the consumer group; empty: {@code carsharing-<spring.application.name>}
     * @param readAttempts how often a record that cannot be read is tried before it goes to {@code <topic>.dlt}
     */
    public record Inbound(
            @DefaultValue("false") boolean enabled,
            @DefaultValue List<String> topics,
            @DefaultValue("") String groupId,
            @DefaultValue("3") int readAttempts
    ) {
    }
}
