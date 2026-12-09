package com.carsharing.reviews.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/**
 * Value object: the host's review of the renter (optional for the host). Its categories are Airbnb's guest categories
 * for a car: did the renter keep in touch, return the car clean, follow the rules of the car. Only the renter and
 * hosts the renter asks to book see it.
 *
 * @param rating        overall, 1 to 5 stars
 * @param communication did the renter keep in touch and answer
 * @param cleanliness   did the renter return the car clean
 * @param rulesFollowed did the renter follow the car's rules (no smoking, fuel, distance, on time)
 * @param comment       text; required for 1 to 3 stars ({@link ReviewRules})
 * @param writtenAt     when the host last saved it
 */
@Embeddable
public record RenterReview(int rating, int communication, int cleanliness, int rulesFollowed, String comment,
                           Instant writtenAt) {

    public RenterReview {
        ReviewRules.stars(rating, "rating");
        ReviewRules.stars(communication, "communication");
        ReviewRules.stars(cleanliness, "cleanliness");
        ReviewRules.stars(rulesFollowed, "rulesFollowed");
        comment = ReviewRules.comment(comment, rating);
        Guard.notNull(writtenAt, "writtenAt");
    }
}
