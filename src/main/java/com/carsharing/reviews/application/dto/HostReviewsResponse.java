package com.carsharing.reviews.application.dto;

import java.util.List;

/** The renters' reviews of the calling host's cars: the host's rating and one page of reviews, newest first. */
public record HostReviewsResponse(RatingSummaryResponse rating, List<CarReviewResponse> reviews, int page,
                                  boolean hasMore) {
}
