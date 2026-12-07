package com.carsharing.inspections.application.dto;

import java.util.UUID;

/**
 * One photo of an inspection. The URLs are {@code null} while Media is still processing the image.
 *
 * @param slot {@code FRONT}, {@code LEFT}, {@code BACK}, {@code RIGHT}, {@code INTERIOR_FRONT}, {@code INTERIOR_BACK}, {@code TRUNK},
 *             {@code DASHBOARD} or {@code DAMAGE}
 */
public record InspectionPhotoResponse(String slot, UUID imageId, boolean processed, String thumbnailUrl,
                                      String mediumUrl, String largeUrl) {
}
