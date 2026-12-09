package com.carsharing.messaging.domain.event;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** Internal to Messaging: a photo of a sent message was processed by Media (it can be shown now) or rejected. */
public record MessagePhotosChanged(UUID eventId, Instant occurredAt, UUID conversationId, UUID messageId)
        implements DomainEvent {

    public static MessagePhotosChanged of(UUID conversationId, UUID messageId, Instant at) {
        return new MessagePhotosChanged(UUID.randomUUID(), at, conversationId, messageId);
    }
}
