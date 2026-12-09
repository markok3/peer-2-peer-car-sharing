package com.carsharing.reviews.domain.model;

import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.Guard;
import java.util.Objects;

/**
 * The rules every review shares (docs/reviews/reviews-v1-plan.md): stars from 1 to 5; a written comment is optional
 * for 4 and 5 stars and required, at least {@value #MIN_COMMENT_FOR_LOW_RATING} characters, for 1 to 3 stars (Turo's
 * rule, so a low rating always says why); at most {@value #MAX_COMMENT} characters.
 */
public final class ReviewRules {

    public static final int MIN_STARS = 1;
    public static final int MAX_STARS = 5;
    public static final int LOW_RATING = 3;
    public static final int MIN_COMMENT_FOR_LOW_RATING = 25;
    public static final int MAX_COMMENT = 1000;

    private ReviewRules() {
    }

    /** Throws unless {@code stars} is a whole number of stars from 1 to 5. */
    public static int stars(int stars, String name) {
        Guard.isTrue(stars >= MIN_STARS && stars <= MAX_STARS, name + " must be from 1 to 5 stars");
        return stars;
    }

    /** The comment without surrounding spaces, {@code null} when empty; checked against the overall rating. */
    public static String comment(String comment, int rating) {
        String text = Objects.isNull(comment) || comment.isBlank() ? null : comment.strip();
        if (Objects.nonNull(text) && text.length() > MAX_COMMENT) {
            throw new FieldRuleViolationException("comment",
                    "A review can be at most %d characters long".formatted(MAX_COMMENT));
        }
        if (rating <= LOW_RATING && (Objects.isNull(text) || text.length() < MIN_COMMENT_FOR_LOW_RATING)) {
            throw new FieldRuleViolationException("comment",
                    "Tell us what went wrong in at least %d characters".formatted(MIN_COMMENT_FOR_LOW_RATING));
        }
        return text;
    }

    /** Text that must be there: a reply. */
    public static String text(String text, String field, int max) {
        if (Objects.isNull(text) || text.isBlank()) {
            throw new FieldRuleViolationException(field, "Write something first");
        }
        String stripped = text.strip();
        if (stripped.length() > max) {
            throw new FieldRuleViolationException(field, "At most %d characters".formatted(max));
        }
        return stripped;
    }

    /** Optional text up to {@code max} characters, {@code null} when empty. */
    public static String optionalText(String text, String name, int max) {
        if (Objects.isNull(text) || text.isBlank()) {
            return null;
        }
        String stripped = text.strip();
        if (stripped.length() > max) {
            throw new BusinessRuleViolationException("%s can be at most %d characters".formatted(name, max));
        }
        return stripped;
    }
}
