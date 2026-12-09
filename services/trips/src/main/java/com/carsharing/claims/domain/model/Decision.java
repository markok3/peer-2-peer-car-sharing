package com.carsharing.claims.domain.model;

import com.carsharing.claims.domain.enums.DecisionOutcome;
import com.carsharing.claims.domain.enums.DecisionReason;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.UUID;

/**
 * Our team's decision on a disputed claim: how much of the claimed amount the renter owes (0 to all of it), why, and
 * the note both sides read. Final.
 *
 * @param decidedBy     the staff member's id (the {@code staff} realm's {@code sub})
 * @param decidedByName the staff member's name as it was when they decided
 */
@Embeddable
public record Decision(@Enumerated(EnumType.STRING) DecisionOutcome outcome, Money approved,
                       @Enumerated(EnumType.STRING) DecisionReason reason, String note, UUID decidedBy,
                       String decidedByName, Instant decidedAt) {

    public Decision {
        Guard.notNull(outcome, "outcome");
        Guard.notNull(approved, "approved");
        Guard.notNull(reason, "reason");
        Guard.notBlank(note, "note");
        Guard.notNull(decidedBy, "decidedBy");
        Guard.notNull(decidedAt, "decidedAt");
    }
}
