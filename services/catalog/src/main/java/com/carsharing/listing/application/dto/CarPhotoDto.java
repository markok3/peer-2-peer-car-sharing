package com.carsharing.listing.application.dto;

import java.util.UUID;

/**
 * A photo of a listing. The URLs are permanent (CDN in production) and {@code null} while Media is still
 * processing the image ({@code processed = false}).
 */
public record CarPhotoDto(
        UUID imageId,
        boolean processed,
        String thumbnailUrl,
        String smallUrl,
        String mediumUrl,
        String largeUrl
) {
}
