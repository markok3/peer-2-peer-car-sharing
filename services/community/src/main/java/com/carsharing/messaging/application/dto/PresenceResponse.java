package com.carsharing.messaging.application.dto;

import java.time.Instant;
import java.util.UUID;

/** A counterpart came online or went offline. Pushed as PRESENCE_CHANGED. */
public record PresenceResponse(String role, UUID accountId, boolean online, Instant lastSeenAt) {
}
