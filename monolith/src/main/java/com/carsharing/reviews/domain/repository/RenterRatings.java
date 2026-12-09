package com.carsharing.reviews.domain.repository;

/**
 * Averages of hosts' shown reviews of one renter. Averages are {@code null} without reviews. Hosts see them from the
 * first review (they decide on a request), unlike the public car ratings.
 */
public record RenterRatings(long reviewCount, Double rating, Double communication, Double cleanliness,
                            Double rulesFollowed) {

    /** The overall average rounded to one decimal, {@code null} without reviews. */
    public Double roundedRating() {
        return CarRatings.oneDecimal(rating);
    }
}
