package com.carsharing.hosts.application.dto;

import java.util.UUID;

/** The host's profile photo with its permanent URLs (CDN in production). */
public record ProfilePhotoResponse(UUID imageId, String thumbnailUrl, String smallUrl, String mediumUrl,
                                   String largeUrl) {
}
