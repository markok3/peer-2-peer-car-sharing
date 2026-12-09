package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Support's typed id of a support agent (the staff account's Keycloak sub), stored in a single UUID column. */
@Embeddable
public record AgentId(UUID value) implements Serializable {

    public AgentId {
        Guard.notNull(value, "AgentId");
    }

    public static AgentId newId() {
        return new AgentId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
