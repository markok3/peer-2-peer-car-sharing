package com.carsharing.messaging.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** A renter and a host can now message each other: their conversation was opened by a booking. */
public record ConversationStarted(UUID eventId, Instant occurredAt, UUID conversationId, UUID renterId, UUID hostId)
        implements DomainEvent {

    public static ConversationStarted of(UUID conversationId, UUID renterId, UUID hostId, Instant at) {
        return new ConversationStarted(UUID.randomUUID(), at, conversationId, renterId, hostId);
    }
}
