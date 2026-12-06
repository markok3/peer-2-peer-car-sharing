package com.carsharing.shared.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Something that happened in the domain, named in the past tense. Implemented by records.
 * Extends jMolecules' {@link org.jmolecules.event.types.DomainEvent} marker, so tools (and Spring Modulith's
 * documentation) recognise every event type.
 */
public interface DomainEvent extends org.jmolecules.event.types.DomainEvent {

    UUID eventId();

    Instant occurredAt();
}
