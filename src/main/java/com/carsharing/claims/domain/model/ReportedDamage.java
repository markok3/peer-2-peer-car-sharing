package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.Guard;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Damage a renter reported in one of the trip's inspections, as Trip inspections reported it: Damage claims' own copy.
 * A claim keeps the damage it points at (JSONB {@code damage_claims.damages}), so the claim shows the evidence as it
 * was when filed.
 *
 * @param stage       {@code CHECK_IN} (found at pick-up: there before the trip) or {@code CHECK_OUT}
 * @param description the renter's note; may be {@code null}
 */
public record ReportedDamage(UUID damageId, String stage, String description, List<Photo> photos, Instant reportedAt) {

    public static final String AT_RETURN = "CHECK_OUT";

    public ReportedDamage {
        Guard.notNull(damageId, "damageId");
        Guard.notBlank(stage, "stage");
        photos = List.copyOf(Objects.requireNonNullElse(photos, List.<Photo>of()));
    }

    /**
     * Only damage found at return can be claimed for: damage found at pick-up was there before the trip. Not named
     * {@code isClaimable}: Hibernate's JSON mapping would store it as a property it cannot read back.
     */
    public boolean foundAtReturn() {
        return AT_RETURN.equals(stage);
    }

    /** A processed photo of the damage (permanent public URLs). */
    public record Photo(String thumbnailUrl, String largeUrl) {
    }
}
