package com.carsharing.media.application.port;

import com.carsharing.media.domain.enums.ImageFormat;
import com.carsharing.media.domain.enums.VariantName;
import java.util.Map;

/**
 * Result of processing one image: the format found in its content, the cleaned master and the variants, all WebP
 * without metadata.
 */
public record ProcessedImage(ImageFormat sourceFormat, Rendition master, Map<VariantName, Rendition> variants) {

    /** One WebP encoded picture and its size in pixels. */
    public record Rendition(byte[] webp, int width, int height) {
    }
}
