package com.carsharing.reviews.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * What hosts said about a renter: count, average (rounded, {@code null} without reviews), category averages and the
 * reviews, newest first. Shown to the renter and to a host the renter asked to book.
 */
public record RenterReviewsResponse(UUID renterId, long reviewCount, Double rating,
                                    List<CategoryAverageResponse> categories, List<RenterReviewResponse> reviews) {
}
