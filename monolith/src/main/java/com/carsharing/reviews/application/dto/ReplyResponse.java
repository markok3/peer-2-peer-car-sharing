package com.carsharing.reviews.application.dto;

import java.time.Instant;

/** The host's reply under a review. */
public record ReplyResponse(String text, Instant repliedAt, String authorName) {
}
