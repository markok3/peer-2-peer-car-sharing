package com.carsharing.media.domain.event;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * Internal to Media: the original file is in S3 and waits to be processed (starts the asynchronous processing).
 */
public record ImageUploaded(UUID eventId, Instant occurredAt, UUID imageId) implements DomainEvent {

    public static ImageUploaded of(UUID imageId) {
        return new ImageUploaded(UUID.randomUUID(), Instant.now(), imageId);
    }
}
