package com.carsharing.inspections.application.dto;

import java.util.UUID;

/** A photo of a damage in the register. The URLs are {@code null} while Media is still processing the image. */
public record DamagePhotoResponse(UUID imageId, boolean processed, String thumbnailUrl, String mediumUrl,
                                  String largeUrl) {
}
