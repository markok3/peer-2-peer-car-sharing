package com.carsharing.reviews.domain.repository;

import java.util.Objects;

/**
 * Averages of renters' shown reviews (of one car, or of all of a host's cars). Averages are {@code null} without
 * reviews.
 * <p>
 * A rating is shown publicly only from {@value #MIN_REVIEWS_TO_SHOW} reviews on (as on Airbnb), so one early review
 * doesn't define a car; before that the car is "New" ({@link #publicRating()}).
 */
public record CarRatings(long reviewCount, Double rating, Double cleanliness, Double maintenance, Double communication,
                         Double convenience, Double accuracy) {

    public static final int MIN_REVIEWS_TO_SHOW = 3;

    /** The overall average rounded to one decimal, or {@code null} while there are fewer than 3 reviews. */
    public Double publicRating() {
        return reviewCount >= MIN_REVIEWS_TO_SHOW ? oneDecimal(rating) : null;
    }

    static Double oneDecimal(Double value) {
        return Objects.isNull(value) ? null : Math.round(value * 10) / 10.0;
    }
}
