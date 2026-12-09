package com.carsharing.reviews.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The renter's review of the trip: overall and per category, 1 to 5 stars; a comment, required for 1 to 3 stars
 * (checked by the domain, which knows the rule).
 */
public record WriteCarReviewRequest(
        @NotNull @Min(1) @Max(5) Integer rating,
        @NotNull @Min(1) @Max(5) Integer cleanliness,
        @NotNull @Min(1) @Max(5) Integer maintenance,
        @NotNull @Min(1) @Max(5) Integer communication,
        @NotNull @Min(1) @Max(5) Integer convenience,
        @NotNull @Min(1) @Max(5) Integer accuracy,
        @Size(max = 1000) String comment
) {
}
