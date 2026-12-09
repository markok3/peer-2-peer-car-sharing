package com.carsharing.reviews.domain.model;

import com.carsharing.reviews.domain.enums.RemovalReason;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;

/**
 * Value object: staff took a published review down. The review stays stored (never deleted) but is no longer shown
 * and no longer counts in any rating.
 *
 * @param note staff's own words, optional
 */
@Embeddable
public record Removal(@Enumerated(EnumType.STRING) RemovalReason reason, String note, Instant removedAt) {

    public static final int MAX_NOTE = 500;

    public Removal {
        Guard.notNull(reason, "reason");
        note = ReviewRules.optionalText(note, "note", MAX_NOTE);
        Guard.notNull(removedAt, "removedAt");
    }
}
