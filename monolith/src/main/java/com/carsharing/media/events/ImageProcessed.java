package com.carsharing.media.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * An image passed the checks and its variants exist: it can be shown and referenced. Published the first time and
 * again after every reprocessing (new variant specification, so new URLs): keep the latest per image.
 * <p>
 * For a {@code PUBLIC} image every variant has a permanent {@code url} (CDN), which owner modules may store with
 * their own data (a listing's photos, a host's avatar). For a {@code PRIVATE} image the urls are {@code null}:
 * store only the id and read it through Media, which checks who is asking and hands out short-lived URLs.
 *
 * @param uploaderKind {@code RENTER}, {@code HOST} or {@code STAFF}
 * @param uploaderId   the uploader's account id (Keycloak {@code sub}). A module that accepts image ids from a request
 *                     keeps (imageId, uploaderId) from this event, to make sure callers attach only their own images
 * @param access       {@code PUBLIC} or {@code PRIVATE}
 * @param specVersion  the variant specification the variants were made with
 * @param width        width of the full image in pixels
 * @param height       height of the full image in pixels
 * @param variants     thumbnail, small, medium and large
 */
@Externalized("carsharing.media.images::#{imageId()}")
public record ImageProcessed(UUID eventId, Instant occurredAt, UUID imageId, String uploaderKind, UUID uploaderId,
                             String access, int specVersion, int width, int height, List<Variant> variants)
        implements DomainEvent {

    public ImageProcessed {
        variants = List.copyOf(variants);
    }

    public static ImageProcessed of(UUID imageId, String uploaderKind, UUID uploaderId, String access,
                                    int specVersion, int width, int height, List<Variant> variants) {
        return new ImageProcessed(UUID.randomUUID(), Instant.now(), imageId, uploaderKind, uploaderId, access,
                specVersion, width, height, variants);
    }

    /**
     * @param name {@code thumbnail}, {@code small}, {@code medium} or {@code large}
     * @param url  permanent URL for a public image, {@code null} for a private one
     */
    public record Variant(String name, String url, int width, int height) {
    }
}
