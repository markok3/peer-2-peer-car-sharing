package com.carsharing.media.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * An uploaded file was not accepted (not an image, an unsupported format, too large, too many pixels) and will
 * never become ready.
 */
@Externalized("carsharing.media.images::#{imageId()}")
public record ImageRejected(UUID eventId, Instant occurredAt, UUID imageId, String uploaderKind, UUID uploaderId,
                            String reason) implements DomainEvent {

    public static ImageRejected of(UUID imageId, String uploaderKind, UUID uploaderId, String reason) {
        return new ImageRejected(UUID.randomUUID(), Instant.now(), imageId, uploaderKind, uploaderId, reason);
    }
}
