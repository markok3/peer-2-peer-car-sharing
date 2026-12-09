package com.carsharing.renters.domain.model;

import com.carsharing.renters.domain.enums.RestrictionKind;
import com.carsharing.renters.domain.enums.RestrictionReason;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Value object: staff's decision to restrict a renter account (support v6), with its statement of reasons (EU Digital
 * Services Act, Article 17): what was decided, the reason code and the words the renter reads. The renter may appeal
 * through a support case until {@code appealUntil} (at least six months, Article 20).
 *
 * @param statement what the renter is told: the facts and the rule, in plain words (20 to 2000 characters)
 * @param decidedBy the staff member who decided (staff {@code sub})
 */
@Embeddable
public record AccountRestriction(
        @Enumerated(EnumType.STRING) RestrictionKind kind,
        @Enumerated(EnumType.STRING) RestrictionReason reason,
        @Column(length = 2000) String statement,
        UUID decidedBy,
        Instant decidedAt,
        Instant appealUntil) {

    public static final int MIN_STATEMENT = 20;
    public static final int MAX_STATEMENT = 2000;
    public static final Period APPEAL_PERIOD = Period.ofMonths(6);

    public AccountRestriction {
        Guard.notNull(kind, "kind");
        Guard.notNull(reason, "reason");
        Guard.notBlank(statement, "statement");
        statement = statement.strip();
        Guard.isTrue(statement.length() >= MIN_STATEMENT && statement.length() <= MAX_STATEMENT,
                "The statement of reasons must be %d to %d characters".formatted(MIN_STATEMENT, MAX_STATEMENT));
        Guard.notNull(decidedBy, "decidedBy");
        Guard.notNull(decidedAt, "decidedAt");
        Guard.notNull(appealUntil, "appealUntil");
    }

    /** A decision taken now, open to appeal for {@link #APPEAL_PERIOD}. */
    public static AccountRestriction decided(RestrictionKind kind, RestrictionReason reason, String statement,
                                             UUID decidedBy, Instant now) {
        Instant appealUntil = now.atOffset(ZoneOffset.UTC).plus(APPEAL_PERIOD).toInstant();
        return new AccountRestriction(kind, reason, statement, decidedBy, now, appealUntil);
    }
}
