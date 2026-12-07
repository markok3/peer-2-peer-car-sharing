package com.carsharing.messaging.application.dto;

/** One participant's reaction: {@code role} is {@code RENTER} or {@code HOST}. */
public record ReactionResponse(String role, String emoji) {
}
