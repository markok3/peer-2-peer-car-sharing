package com.carsharing.media.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;

/**
 * Width and height in pixels.
 */
@Embeddable
public record ImageDimensions(Integer width, Integer height) {

    public ImageDimensions {
        Guard.notNull(width, "width");
        Guard.notNull(height, "height");
        Guard.isTrue(width > 0 && height > 0, "width and height must be above zero");
    }

    public long pixels() {
        return (long) width * height;
    }

    public int longestEdge() {
        return Math.max(width, height);
    }
}
