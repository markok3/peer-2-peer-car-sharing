package com.carsharing.claims.domain.model;

import com.carsharing.claims.domain.enums.Party;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Identity of a {@link PartyName}: one per account, and renters and hosts are separate accounts (their ids come from
 * different Keycloak realms), so the id is made from both.
 */
@Embeddable
public record PartyNameId(UUID value) implements Serializable {

    public PartyNameId {
        Guard.notNull(value, "PartyNameId");
    }

    public static PartyNameId of(Party party, UUID accountId) {
        Guard.notNull(party, "party");
        Guard.notNull(accountId, "accountId");
        return new PartyNameId(UUID.nameUUIDFromBytes((party.name() + ":" + accountId).getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
