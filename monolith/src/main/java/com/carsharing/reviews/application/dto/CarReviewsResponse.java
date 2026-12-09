package com.carsharing.reviews.application.dto;

import java.util.List;

/**
 * A car's reviews for its public page: the car's rating, its host's rating over all their cars, and one page of
 * reviews, newest first.
 */
public record CarReviewsResponse(RatingSummaryResponse car, RatingSummaryResponse host,
                                 List<CarReviewResponse> reviews, int page, boolean hasMore) {
}
