package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Identity of a {@link ParticipantName}: one per account, and renters and hosts are separate accounts (their ids come from
 * different Keycloak realms), so the id is made from both.
 */
@Embeddable
public record ParticipantNameId(UUID value) implements Serializable {

    public ParticipantNameId {
        Guard.notNull(value, "ParticipantNameId");
    }

    public static ParticipantNameId of(ParticipantRole role, UUID accountId) {
        Guard.notNull(role, "role");
        Guard.notNull(accountId, "accountId");
        return new ParticipantNameId(UUID.nameUUIDFromBytes((role.name() + ":" + accountId).getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
