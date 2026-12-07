package com.carsharing.messaging.domain.event;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * Internal to Messaging: its copy of a participant's image was created or changed (Media processed, reprocessed or
 * rejected it). Handled after commit, so messages already showing the image are pushed again with its new state.
 */
public record ParticipantImageChanged(UUID eventId, Instant occurredAt, UUID imageId, String uploaderRole,
                                      UUID uploaderId) implements DomainEvent {

    public static ParticipantImageChanged of(UUID imageId, String uploaderRole, UUID uploaderId, Instant at) {
        return new ParticipantImageChanged(UUID.randomUUID(), at, imageId, uploaderRole, uploaderId);
    }
}
