package com.carsharing.reviews.domain.model;

import com.carsharing.reviews.domain.enums.Party;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Identity of a {@link ReviewerName}: one per account, and renters and hosts are separate accounts (their ids come from
 * different Keycloak realms), so the id is made from both.
 */
@Embeddable
public record ReviewerNameId(UUID value) implements Serializable {

    public ReviewerNameId {
        Guard.notNull(value, "ReviewerNameId");
    }

    public static ReviewerNameId of(Party party, UUID accountId) {
        Guard.notNull(party, "party");
        Guard.notNull(accountId, "accountId");
        return new ReviewerNameId(UUID.nameUUIDFromBytes((party.name() + ":" + accountId).getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
