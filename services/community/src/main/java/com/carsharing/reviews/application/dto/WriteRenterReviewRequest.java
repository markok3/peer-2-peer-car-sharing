package com.carsharing.reviews.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The host's review of the renter: overall and per category, 1 to 5 stars; a comment, required for 1 to 3 stars. */
public record WriteRenterReviewRequest(
        @NotNull @Min(1) @Max(5) Integer rating,
        @NotNull @Min(1) @Max(5) Integer communication,
        @NotNull @Min(1) @Max(5) Integer cleanliness,
        @NotNull @Min(1) @Max(5) Integer rulesFollowed,
        @Size(max = 1000) String comment
) {
}
