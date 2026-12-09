package com.carsharing.reviews.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/**
 * Value object: the host's public reply under the renter's review. One per review, never changed.
 */
@Embeddable
public record Reply(String text, Instant repliedAt) {

    public static final int MAX_TEXT = 1000;

    public Reply {
        text = ReviewRules.text(text, "text", MAX_TEXT);
        Guard.notNull(repliedAt, "repliedAt");
    }
}
