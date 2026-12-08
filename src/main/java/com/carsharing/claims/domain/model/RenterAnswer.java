package com.carsharing.claims.domain.model;

import com.carsharing.claims.domain.enums.AnswerKind;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;

/**
 * The renter's answer to a claim: accepted or disputed, with what they said (required to dispute).
 *
 * @param comment {@code null} when the renter accepted without a word
 */
@Embeddable
public record RenterAnswer(@Enumerated(EnumType.STRING) AnswerKind answer, String comment, Instant answeredAt) {

    public RenterAnswer {
        Guard.notNull(answer, "answer");
        Guard.notNull(answeredAt, "answeredAt");
    }

    public boolean accepted() {
        return answer == AnswerKind.ACCEPTED;
    }
}
