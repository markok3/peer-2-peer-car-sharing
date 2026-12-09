package com.carsharing.reviews.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/**
 * Value object: the renter's review of the trip, that is of the car and its host. The overall rating is its own
 * judgement, not the average of the categories (as on Airbnb); the categories are Turo's. Only the overall rating and
 * the comment are shown publicly one by one; the categories are shown as averages.
 *
 * @param rating        overall, 1 to 5 stars
 * @param cleanliness   was the car clean
 * @param maintenance   was the car in good working order
 * @param communication did the host answer and keep the renter informed
 * @param convenience   were pick-up and return easy
 * @param accuracy      was the car as listed
 * @param comment       public text; required for 1 to 3 stars ({@link ReviewRules})
 * @param writtenAt     when the renter last saved it
 */
@Embeddable
public record CarReview(int rating, int cleanliness, int maintenance, int communication, int convenience, int accuracy,
                        String comment, Instant writtenAt) {

    public CarReview {
        ReviewRules.stars(rating, "rating");
        ReviewRules.stars(cleanliness, "cleanliness");
        ReviewRules.stars(maintenance, "maintenance");
        ReviewRules.stars(communication, "communication");
        ReviewRules.stars(convenience, "convenience");
        ReviewRules.stars(accuracy, "accuracy");
        comment = ReviewRules.comment(comment, rating);
        Guard.notNull(writtenAt, "writtenAt");
    }
}
