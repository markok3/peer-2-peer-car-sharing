package com.carsharing.shared.domain;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Transient;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.AfterDomainEventPublication;
import org.springframework.data.domain.DomainEvents;

/**
 * Base class for aggregate roots. An aggregate root is a JPA {@code @Entity} with a typed {@code @EmbeddedId}.
 * <p>
 * Records domain events. They are published by Spring Data when the aggregate is saved through its repository
 * ({@code @DomainEvents}), inside the same transaction, so Spring Modulith stores them in the event publication
 * registry (the outbox) together with the change.
 */
@MappedSuperclass
public abstract class BaseAggregateRoot extends BaseEntity {

    @Transient
    private final transient List<DomainEvent> domainEvents = new ArrayList<>();

    protected void registerEvent(DomainEvent event) {
        domainEvents.add(Guard.notNull(event, "event"));
    }

    @DomainEvents
    protected Collection<DomainEvent> domainEvents() {
        return List.copyOf(domainEvents);
    }

    @AfterDomainEventPublication
    protected void clearDomainEvents() {
        domainEvents.clear();
    }
}
