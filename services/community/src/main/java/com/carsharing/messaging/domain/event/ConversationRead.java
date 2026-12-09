package com.carsharing.messaging.domain.event;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * Internal to Messaging: a participant's read marker moved forward ({@code readerRole} RENTER or HOST). Pushed to
 * both sides, so the writer's ticks turn into "read".
 */
public record ConversationRead(UUID eventId, Instant occurredAt, UUID conversationId, String readerRole,
                               long upToSequence, UUID renterId, UUID hostId) implements DomainEvent {

    public static ConversationRead of(UUID conversationId, String readerRole, long upToSequence, UUID renterId,
                                      UUID hostId, Instant at) {
        return new ConversationRead(UUID.randomUUID(), at, conversationId, readerRole, upToSequence, renterId, hostId);
    }
}
