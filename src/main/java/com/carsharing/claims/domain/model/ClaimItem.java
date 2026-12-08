package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.Guard;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One thing the host claims for: what was damaged, what repairing it costs, the damage the renter reported at return
 * that shows it (ids from the trip's inspections) and the host's own photos (Media images). Stored as JSONB in
 * {@code damage_claims.items}; the amount is in the claim's currency.
 *
 * @param estimate  the repair estimate, above 0 and at most {@link #MAX_ESTIMATE}
 * @param damageIds damage from the trip's check-out, at most {@link #MAX_DAMAGES}
 * @param photoIds  the host's photos, at most {@link #MAX_PHOTOS}
 */
public record ClaimItem(String description, BigDecimal estimate, List<UUID> damageIds, List<UUID> photoIds) {

    public static final int MIN_DESCRIPTION = 10;
    public static final int MAX_DESCRIPTION = 1000;
    public static final BigDecimal MAX_ESTIMATE = new BigDecimal("50000.00");
    public static final int MAX_DAMAGES = 8;
    public static final int MAX_PHOTOS = 10;

    public ClaimItem {
        description = Guard.notBlank(description, "description").strip();
        if (description.length() < MIN_DESCRIPTION || description.length() > MAX_DESCRIPTION) {
            throw new FieldRuleViolationException("description", "Describe the damage in %d to %d characters"
                    .formatted(MIN_DESCRIPTION, MAX_DESCRIPTION));
        }
        Guard.notNull(estimate, "estimate");
        if (estimate.signum() <= 0 || estimate.compareTo(MAX_ESTIMATE) > 0
                || estimate.stripTrailingZeros().scale() > 2) {
            throw new FieldRuleViolationException("estimate", "The estimate must be above 0 and at most "
                    + MAX_ESTIMATE.toPlainString() + ", in cents at most");
        }
        estimate = estimate.setScale(2, RoundingMode.UNNECESSARY);
        damageIds = List.copyOf(Objects.requireNonNullElse(damageIds, List.<UUID>of()).stream().distinct().toList());
        photoIds = List.copyOf(Objects.requireNonNullElse(photoIds, List.<UUID>of()).stream().distinct().toList());
        if (damageIds.size() > MAX_DAMAGES) {
            throw new FieldRuleViolationException("damageIds", "Link at most " + MAX_DAMAGES + " damages per item");
        }
        if (photoIds.size() > MAX_PHOTOS) {
            throw new FieldRuleViolationException("photoIds", "Add at most " + MAX_PHOTOS + " photos per item");
        }
    }
}
