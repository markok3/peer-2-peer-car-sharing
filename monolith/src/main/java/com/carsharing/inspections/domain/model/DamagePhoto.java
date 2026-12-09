package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Objects;
import java.util.UUID;

/**
 * A photo of a damage in the register: the Media image and its permanent URLs once processed (JSONB in
 * {@code car_damages.photos}).
 *
 * @param specVersion the Media processing version the URLs belong to; 0 while processing
 * @param urls        {@code null} while Media is still processing the image
 */
public record DamagePhoto(UUID imageId, int specVersion, ImageUrls urls) {

    public DamagePhoto {
        Guard.notNull(imageId, "imageId");
    }

    public static DamagePhoto of(InspectionPhoto photo) {
        return new DamagePhoto(photo.imageId(), photo.specVersion(), photo.urls());
    }

    public static DamagePhoto of(RenterImage image) {
        return new DamagePhoto(image.getId().value(), image.getSpecVersion(), image.getUrls());
    }

    /** Not named {@code isProcessed}: Hibernate's JSON mapping would store it as a property it cannot read back. */
    public boolean processed() {
        return Objects.nonNull(urls);
    }

    public boolean shows(ImageId image) {
        return imageId.equals(image.value());
    }
}
