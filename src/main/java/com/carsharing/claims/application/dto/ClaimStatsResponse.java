package com.carsharing.claims.application.dto;

/** For the staff console: claims waiting for a decision, and claims waiting for the renter. */
public record ClaimStatsResponse(long inReview, long awaitingRenter) {
}
