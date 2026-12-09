package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.support.domain.enums.RequesterKind;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Support's typed id of a {@link RequesterStanding}: one per account, made from its kind and id (a renter and a host
 * are different accounts even with the same id), stored in a single UUID column.
 */
@Embeddable
public record StandingId(UUID value) implements Serializable {

    public StandingId {
        Guard.notNull(value, "StandingId");
    }

    public static StandingId of(RequesterKind kind, UUID accountId) {
        Guard.notNull(kind, "kind");
        Guard.notNull(accountId, "accountId");
        return new StandingId(UUID.nameUUIDFromBytes((kind.name() + ":" + accountId)
                .getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
