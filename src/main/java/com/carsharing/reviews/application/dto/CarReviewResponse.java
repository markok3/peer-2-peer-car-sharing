package com.carsharing.reviews.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A renter's published review as a car page (or the host's reviews page) lists it: overall stars, comment, author and
 * the host's reply. {@code canReply}: only on the host's own list, the host may still reply.
 */
public record CarReviewResponse(UUID bookingId, UUID listingId, String carName, int rating, String comment,
                                String authorName, LocalDate tripEndedOn, Instant publishedAt, ReplyResponse reply,
                                boolean canReply) {
}
