package com.carsharing.media.domain.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * File formats accepted for upload. Every image is stored as WebP after processing, whatever it was uploaded as.
 */
public enum ImageFormat {

    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp");

    private final String mediaType;

    ImageFormat(String mediaType) {
        this.mediaType = mediaType;
    }

    public String mediaType() {
        return mediaType;
    }

    public static Optional<ImageFormat> fromMediaType(String mediaType) {
        String normalized = mediaType.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(format -> format.mediaType.equals(normalized)).findFirst();
    }
}
