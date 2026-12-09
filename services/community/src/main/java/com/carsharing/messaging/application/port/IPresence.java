package com.carsharing.messaging.application.port;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.util.UUID;

/**
 * Who is online. Presence is not stored: an in-memory tracker counts live WebSocket sessions per account (one
 * instance only; a Redis-backed tracker can replace it behind this port).
 */
public interface IPresence {

    PresenceStatus statusOf(ParticipantRole role, UUID accountId);
}
