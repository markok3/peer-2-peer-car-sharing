package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.ListingRemovalReason;
import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.UUID;

/**
 * Value object (support v6): our team removed the listing from the platform, why (a statement of reasons the host
 * gets, EU DSA Article 17), who, when, and the status to go back to when it is restored. Stored as {@code removal_*}
 * columns of the listing.
 */
@Embeddable
public record ListingRemoval(
        @Enumerated(EnumType.STRING) ListingRemovalReason reason,
        String statement,
        UUID removedBy,
        Instant removedAt,
        @Enumerated(EnumType.STRING) ListingStatus statusBefore
) {

    public static final int MIN_STATEMENT = 20;
    public static final int MAX_STATEMENT = 2000;

    public ListingRemoval {
        Guard.notNull(reason, "reason");
        Guard.notBlank(statement, "statement");
        statement = statement.strip();
        Guard.isTrue(statement.length() >= MIN_STATEMENT && statement.length() <= MAX_STATEMENT,
                "The statement to the host is %d to %d characters".formatted(MIN_STATEMENT, MAX_STATEMENT));
        Guard.notNull(removedBy, "removedBy");
        Guard.notNull(removedAt, "removedAt");
        Guard.notNull(statusBefore, "statusBefore");
    }
}
