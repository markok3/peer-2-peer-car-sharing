package com.carsharing.messaging.application.port;

import java.time.Instant;

/**
 * Whether an account has the app open right now (a live WebSocket session) and when it was last seen.
 *
 * @param lastSeenAt when its last session closed; {@code null} while online or if never seen since the API started
 */
public record PresenceStatus(boolean online, Instant lastSeenAt) {

    public static PresenceStatus unknown() {
        return new PresenceStatus(false, null);
    }
}
