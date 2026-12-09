package com.carsharing.messaging.application.port;

import com.carsharing.messaging.application.dto.RealtimeEvent;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.util.UUID;

/**
 * Pushes an event to every open session of one account (its user queue). Implemented with STOMP; an account with
 * no open session simply misses it and reloads when it connects.
 */
public interface IRealtimePublisher {

    /** The user destination every event goes to; the only one a client may subscribe to. */
    String QUEUE = "/queue/messaging";

    /** What the client subscribes to (Spring resolves it to the caller's own sessions). */
    String USER_QUEUE = "/user" + QUEUE;

    void publish(ParticipantRole role, UUID accountId, RealtimeEvent event);
}
