package com.carsharing.messaging.application.dto;

import java.time.Instant;

/**
 * A single-use ticket for the WebSocket CONNECT frame (header {@code ticket}), valid until {@code expiresAt}.
 *
 * @param destination the one destination the client may subscribe to
 */
public record RealtimeTicketResponse(String ticket, Instant expiresAt, String destination) {
}
