package com.carsharing.notifications.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** A support agent's id in Notifications: the staff account's id (Keycloak {@code sub} of the staff realm). */
@Embeddable
public record AgentId(UUID value) implements Serializable {

    public AgentId {
        Guard.notNull(value, "AgentId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
