package com.carsharing.messaging.application.port;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Single-use tickets for the WebSocket CONNECT. The browser never holds an access token (it stays in the frontend's
 * session cookie), so the logged-in account asks the REST API for a ticket and the browser sends that instead.
 */
public interface IRealtimeTickets {

    Ticket issue(ParticipantRole role, UUID accountId, Duration ttl);

    record Ticket(String value, Instant expiresAt) {
    }
}
