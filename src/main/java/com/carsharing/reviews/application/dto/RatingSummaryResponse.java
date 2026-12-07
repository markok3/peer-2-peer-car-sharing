package com.carsharing.reviews.application.dto;

import java.util.List;

/**
 * A rating from renters' shown reviews (of a car, or of all of a host's cars). {@code rating} is {@code null} while
 * there are fewer than 3 reviews (shown as "New"); {@code categories} is empty then too.
 */
public record RatingSummaryResponse(long reviewCount, Double rating, List<CategoryAverageResponse> categories) {
}
