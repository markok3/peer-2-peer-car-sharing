package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.PhotoStatus;
import com.carsharing.shared.domain.Guard;
import java.util.UUID;

/**
 * A photo of a message as it shows right now (not persisted): worked out by {@link Message#photosAsShown} from the
 * image ids the message keeps and Messaging's copy of the images ({@link ParticipantImage}), every time it is read.
 *
 * @param width  width of the full image in pixels; 0 unless {@code READY}
 * @param height height of the full image in pixels; 0 unless {@code READY}
 * @param urls   the permanent URLs; {@code null} unless {@code READY}
 */
public record ShownPhoto(UUID imageId, PhotoStatus status, int width, int height, ImageUrls urls) {

    public ShownPhoto {
        Guard.notNull(imageId, "imageId");
        Guard.notNull(status, "status");
    }

    static ShownPhoto processing(ImageId imageId) {
        return new ShownPhoto(imageId.value(), PhotoStatus.PROCESSING, 0, 0, null);
    }

    static ShownPhoto rejected(ImageId imageId) {
        return new ShownPhoto(imageId.value(), PhotoStatus.REJECTED, 0, 0, null);
    }

    static ShownPhoto ready(ParticipantImage image) {
        return new ShownPhoto(image.getId().value(), PhotoStatus.READY, image.getWidth(), image.getHeight(),
                image.getUrls());
    }
}
