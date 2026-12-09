package com.carsharing.hosts.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * What other people may see of a host changed: the first name or the profile photo. Published when the account is
 * opened, when the host changes either of them, when Media reprocesses the photo, and once for accounts opened before
 * this event existed ({@code PublicProfileBackfillJob}). Other modules keep a local copy for their own screens (the
 * car page, trips, chats); later events replace earlier ones ({@code occurredAt}).
 *
 * @param firstName         the host's first name only; never the last name, email or phone
 * @param photoThumbnailUrl the permanent URL of the profile photo's thumbnail (320 px, public image), {@code null}
 *                          while the host has no photo
 */
@Externalized("carsharing.hosts.host-accounts::#{hostId()}")
public record HostPublicProfileChanged(UUID eventId, Instant occurredAt, UUID hostId, String firstName,
                                       String photoThumbnailUrl) implements DomainEvent {

    public static HostPublicProfileChanged of(UUID hostId, String firstName, String photoThumbnailUrl) {
        return new HostPublicProfileChanged(UUID.randomUUID(), Instant.now(), hostId, firstName, photoThumbnailUrl);
    }
}
