package com.carsharing.media.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies an image. Other modules keep this value (as a plain UUID) to refer to the image.
 */
@Embeddable
public record ImageId(UUID value) implements Serializable {

    public ImageId {
        Guard.notNull(value, "ImageId");
    }

    public static ImageId newId() {
        return new ImageId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
