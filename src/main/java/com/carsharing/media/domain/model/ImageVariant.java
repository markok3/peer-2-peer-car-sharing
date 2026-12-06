package com.carsharing.media.domain.model;

import com.carsharing.media.domain.enums.VariantName;
import com.carsharing.shared.domain.Guard;

/**
 * One resized copy of an image, stored as WebP under {@code key}. Kept in a JSONB column of the image.
 */
public record ImageVariant(VariantName name, String key, int width, int height, long sizeBytes) {

    public ImageVariant {
        Guard.notNull(name, "variant name");
        Guard.notBlank(key, "variant key");
        Guard.isTrue(width > 0 && height > 0 && sizeBytes > 0, "a variant has a size and dimensions");
    }
}
