package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.util.UUID;

/**
 * A staff member acting on a case, and the agent a case is assigned to: the staff account id and the name copied
 * from their login.
 */
@Embeddable
public record Assignee(UUID agentId, String name) {

    public Assignee {
        Guard.notNull(agentId, "agentId");
        name = Guard.notBlank(name, "agent name");
    }

    /** How requesters see the agent: the first name only. */
    public String firstName() {
        return name.split("\\s+")[0];
    }

    public boolean isAgent(UUID otherId) {
        return agentId.equals(otherId);
    }
}
