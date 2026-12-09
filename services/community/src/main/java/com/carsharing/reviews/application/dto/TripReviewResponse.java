package com.carsharing.reviews.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A trip's reviews as the caller (its renter or host) may see them.
 *
 * @param status                {@code OPEN}, {@code PUBLISHED} or {@code CLOSED}
 * @param viewerRole            {@code RENTER} or {@code HOST}
 * @param canWrite              the caller may write or change their review now
 * @param counterpartHasWritten the other side wrote theirs (it stays hidden until published)
 * @param carReview             the renter's review: always for the renter, for the host once published
 * @param renterReview          the host's review: always for the host, for the renter once published
 * @param canReply              the caller (the host) may reply to the renter's review now
 */
public record TripReviewResponse(UUID bookingId, UUID listingId, String carName, LocalDate tripEndedOn, String status,
                                 Instant closesAt, Instant publishedAt, String viewerRole, String counterpartName,
                                 boolean canWrite, boolean counterpartHasWritten, CarReviewDetailsResponse carReview,
                                 RenterReviewDetailsResponse renterReview, boolean canReply) {
}
