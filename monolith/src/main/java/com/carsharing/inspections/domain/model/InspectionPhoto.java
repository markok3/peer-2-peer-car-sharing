package com.carsharing.inspections.domain.model;

import com.carsharing.inspections.domain.enums.PhotoSlot;
import com.carsharing.shared.domain.Guard;
import java.util.Objects;
import java.util.UUID;

/**
 * One photo of an inspection: what it shows and the Media image, with its permanent URLs once Media has processed
 * it. Kept inside the inspection (JSONB), so an inspection is shown without calling Media.
 *
 * @param specVersion the Media processing version the URLs belong to; 0 while processing
 * @param urls        {@code null} while Media is still processing the image
 */
public record InspectionPhoto(PhotoSlot slot, UUID imageId, int specVersion, ImageUrls urls) {

    public InspectionPhoto {
        Guard.notNull(slot, "slot");
        Guard.notNull(imageId, "imageId");
    }

    public static InspectionPhoto processing(PhotoSlot slot, ImageId imageId) {
        return new InspectionPhoto(slot, imageId.value(), 0, null);
    }

    public static InspectionPhoto of(PhotoSlot slot, RenterImage image) {
        return new InspectionPhoto(slot, image.getId().value(), image.getSpecVersion(), image.getUrls());
    }

    /** Not named {@code isProcessed}: Hibernate's JSON mapping would store it as a property it cannot read back. */
    public boolean processed() {
        return Objects.nonNull(urls);
    }

    public boolean shows(ImageId image) {
        return imageId.equals(image.value());
    }

    public boolean in(PhotoSlot other) {
        return slot == other;
    }
}
