package com.carsharing.reviews.application.dto;

import java.time.Instant;

/** The host's review of the renter with its categories, as the host (their own) or the renter (once published) reads it. */
public record RenterReviewDetailsResponse(int rating, int communication, int cleanliness, int rulesFollowed,
                                          String comment, Instant writtenAt, String authorName, boolean removed) {
}
