package com.carsharing.messaging.application.port;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.util.UUID;

/**
 * Application event (not a domain event, never stored): an account came online (its first session opened) or went
 * offline (its last session closed). Published by the presence tracker; pushed to the account's counterparts.
 */
public record PresenceChanged(ParticipantRole role, UUID accountId, PresenceStatus status) {
}
