package com.carsharing.messaging.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * A message was added to a conversation: by its renter or host ({@code senderRole} RENTER or HOST, {@code senderId}
 * their account id) or by the platform ({@code SYSTEM}, a booking notice, {@code senderId} null). Carries both
 * participants so listeners know who to tell without asking Messaging.
 */
public record MessageSent(UUID eventId, Instant occurredAt, UUID conversationId, UUID messageId, long sequence,
                          String senderRole, UUID senderId, UUID renterId, UUID hostId) implements DomainEvent {

    public static MessageSent of(UUID conversationId, UUID messageId, long sequence, String senderRole,
                                 UUID senderId, UUID renterId, UUID hostId, Instant at) {
        return new MessageSent(UUID.randomUUID(), at, conversationId, messageId, sequence, senderRole, senderId,
                renterId, hostId);
    }
}
