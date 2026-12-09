package com.carsharing.messaging.domain.event;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** Internal to Messaging: a participant reacted to a message, changed or removed their reaction. */
public record MessageReactionChanged(UUID eventId, Instant occurredAt, UUID conversationId, UUID messageId)
        implements DomainEvent {

    public static MessageReactionChanged of(UUID conversationId, UUID messageId, Instant at) {
        return new MessageReactionChanged(UUID.randomUUID(), at, conversationId, messageId);
    }
}
