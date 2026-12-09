package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Objects;
import java.util.UUID;

/**
 * One photo of a listing: a Media image, with its permanent URLs once Media has processed it. Kept inside the
 * listing (JSONB, in display order, cover photo first), so a listing is shown without calling Media.
 *
 * @param specVersion the Media processing version the URLs belong to; 0 while processing
 * @param urls        {@code null} while Media is still processing the image
 */
public record CarPhoto(UUID imageId, int specVersion, ImageUrls urls) {

    public CarPhoto {
        Guard.notNull(imageId, "imageId");
    }

    public static CarPhoto processing(ImageId imageId) {
        return new CarPhoto(imageId.value(), 0, null);
    }

    public static CarPhoto of(HostImage image) {
        return new CarPhoto(image.getId().value(), image.getSpecVersion(), image.getUrls());
    }

    /** Not named {@code isProcessed}: Hibernate's JSON mapping would store it as a property it cannot read back. */
    public boolean processed() {
        return Objects.nonNull(urls);
    }

    public boolean shows(ImageId image) {
        return imageId.equals(image.value());
    }
}
