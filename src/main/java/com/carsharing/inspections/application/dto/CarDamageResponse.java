package com.carsharing.inspections.application.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A damage in a car's register.
 *
 * @param status          {@code ACTIVE} (known damage) or {@code REPAIRED}
 * @param reportedAtStage {@code CHECK_IN} or {@code CHECK_OUT}
 * @param timesSeenAgain  how often later renters confirmed it is still there
 * @param repairedAt      repaired damage only (host's history)
 * @param repairNote      the host's note on the repair, if any
 */
public record CarDamageResponse(
        UUID id,
        UUID listingId,
        String description,
        List<DamagePhotoResponse> photos,
        String status,
        String reportedAtStage,
        Instant reportedAt,
        int timesSeenAgain,
        Instant lastSeenAt,
        Instant repairedAt,
        String repairNote
) {
}
