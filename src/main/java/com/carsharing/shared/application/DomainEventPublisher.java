package com.carsharing.shared.application;

import com.carsharing.shared.domain.AggregateRoot;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes the events an aggregate recorded. Call it inside the transaction that saved the aggregate:
 * Spring Modulith stores every publication in the event publication registry (the outbox) in that same transaction.
 */
@Component
@RequiredArgsConstructor
public class DomainEventPublisher {

    private final ApplicationEventPublisher publisher;

    public void publishEventsOf(AggregateRoot<?> aggregate) {
        aggregate.pullDomainEvents().forEach(publisher::publishEvent);
    }
}
