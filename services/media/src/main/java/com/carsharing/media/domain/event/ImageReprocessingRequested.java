package com.carsharing.media.domain.event;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * Internal to Media: a ready image was made with an older variant specification and its variants are generated
 * again from its master (for example after a new size was added).
 */
public record ImageReprocessingRequested(UUID eventId, Instant occurredAt, UUID imageId, int specVersion)
        implements DomainEvent {

    public static ImageReprocessingRequested of(UUID imageId, int specVersion) {
        return new ImageReprocessingRequested(UUID.randomUUID(), Instant.now(), imageId, specVersion);
    }
}
