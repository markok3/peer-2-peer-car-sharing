package com.carsharing.reviews.application.dto;

import java.time.Instant;

/**
 * The renter's review of a trip with its categories, as the renter (their own) or the host (once published) reads it
 * on the trip page. {@code removed}: staff took it down; only its author still sees it.
 */
public record CarReviewDetailsResponse(int rating, int cleanliness, int maintenance, int communication,
                                       int convenience, int accuracy, String comment, Instant writtenAt,
                                       String authorName, ReplyResponse reply, boolean removed) {
}
