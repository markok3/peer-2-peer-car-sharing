package com.carsharing.notifications.domain.model;

import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Identity of a {@link RecipientContact}: one per account, and renters and hosts are separate accounts (their ids come
 * from different Keycloak realms), so the id is made from both.
 */
@Embeddable
public record RecipientContactId(UUID value) implements Serializable {

    public RecipientContactId {
        Guard.notNull(value, "RecipientContactId");
    }

    public static RecipientContactId of(RecipientKind kind, UUID accountId) {
        Guard.notNull(kind, "kind");
        Guard.notNull(accountId, "accountId");
        return new RecipientContactId(UUID.nameUUIDFromBytes((kind.name() + ":" + accountId)
                .getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
