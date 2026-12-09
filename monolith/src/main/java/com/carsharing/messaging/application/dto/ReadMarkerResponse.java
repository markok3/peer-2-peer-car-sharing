package com.carsharing.messaging.application.dto;

import java.util.UUID;

/** A participant ({@code role} RENTER or HOST) has read up to {@code upToSequence}. Pushed as CONVERSATION_READ. */
public record ReadMarkerResponse(UUID conversationId, String role, long upToSequence) {
}
