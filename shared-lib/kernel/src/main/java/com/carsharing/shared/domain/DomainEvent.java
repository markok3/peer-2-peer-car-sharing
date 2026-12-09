package com.carsharing.shared.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Something that happened in the domain, named in the past tense.
 * Implemented by records.
 */
public interface DomainEvent {

    UUID eventId();

    Instant occurredAt();
}
