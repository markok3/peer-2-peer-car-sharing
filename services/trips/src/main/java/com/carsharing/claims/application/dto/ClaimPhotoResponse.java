package com.carsharing.claims.application.dto;

import java.util.UUID;

/**
 * A host's photo on a claim.
 *
 * @param status {@code PROCESSING}, {@code READY} or {@code REJECTED}; the URLs only when ready
 */
public record ClaimPhotoResponse(UUID imageId, String status, String thumbnailUrl, String largeUrl) {
}
