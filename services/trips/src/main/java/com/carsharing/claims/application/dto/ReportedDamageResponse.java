package com.carsharing.claims.application.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Damage the renter reported in the trip's inspections.
 *
 * @param stage     {@code CHECK_IN} or {@code CHECK_OUT}
 * @param claimable found at return, so a claim may point at it
 */
public record ReportedDamageResponse(UUID damageId, String stage, String description,
                                     List<DamagePhotoResponse> photos, Instant reportedAt, boolean claimable) {
}
