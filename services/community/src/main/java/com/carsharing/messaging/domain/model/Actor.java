package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.shared.domain.Guard;
import java.util.UUID;

/**
 * The renter or host acting in Messaging: which side they log in as and their account id (the Keycloak {@code sub}).
 * Not persisted; the application service builds it from the access token.
 */
public record Actor(ParticipantRole role, UUID accountId) {

    public Actor {
        Guard.notNull(role, "role");
        Guard.notNull(accountId, "accountId");
    }
}
