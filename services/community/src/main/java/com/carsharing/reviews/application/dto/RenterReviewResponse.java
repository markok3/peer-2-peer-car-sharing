package com.carsharing.reviews.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A host's published review of a renter. */
public record RenterReviewResponse(UUID bookingId, int rating, String comment, String authorName,
                                   LocalDate tripEndedOn, Instant publishedAt) {
}
