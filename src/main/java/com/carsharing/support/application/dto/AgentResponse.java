package com.carsharing.support.application.dto;

import java.time.Instant;
import java.util.UUID;

public record AgentResponse(UUID id, String displayName, String email, Instant lastSeenAt) {
}
