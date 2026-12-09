package com.carsharing.support.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * How to reach a support agent as it is now (migration step 0b, docs/architecture/migration-step-0b-contact-copies-v1.md):
 * published when a staff member is first linked as an agent and whenever a later sign-in brings a different name or
 * email. Notifications keeps its own copy from it (to alert the assignee of a late case) instead of asking Support; the
 * latest {@code occurredAt} wins. Compacted topic keyed by the agent id.
 *
 * @param email {@code null} when the staff login has no email
 */
@Externalized("carsharing.support.agent-contacts::#{agentId()}")
public record AgentContactDetailsChanged(UUID eventId, Instant occurredAt, UUID agentId, String name, String email)
        implements DomainEvent {

    public static AgentContactDetailsChanged of(UUID agentId, String name, String email) {
        return new AgentContactDetailsChanged(UUID.randomUUID(), Instant.now(), agentId, name, email);
    }
}
