package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;
import java.util.Objects;

/** How the requester rated the help (CSAT): 1 to 5 stars and an optional comment. */
@Embeddable
public record Satisfaction(@Column(name = "satisfaction_rating") Integer rating,
                           @Column(name = "satisfaction_comment") String comment,
                           @Column(name = "satisfaction_rated_at") Instant ratedAt) {

    public static final int MAX_COMMENT = 1000;

    public Satisfaction {
        Guard.notNull(rating, "rating");
        Guard.notNull(ratedAt, "ratedAt");
        if (rating < 1 || rating > 5) {
            throw new BusinessRuleViolationException("A rating is 1 to 5 stars");
        }
        comment = Objects.isNull(comment) || comment.isBlank() ? null : comment.strip();
        if (Objects.nonNull(comment) && comment.length() > MAX_COMMENT) {
            throw new BusinessRuleViolationException("A comment is at most %d characters".formatted(MAX_COMMENT));
        }
    }
}
