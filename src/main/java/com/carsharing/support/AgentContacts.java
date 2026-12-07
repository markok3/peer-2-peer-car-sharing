package com.carsharing.support;

import java.util.Optional;
import java.util.UUID;

/**
 * Open host service of Support: how to reach a support agent (a staff account that works cases). Notifications asks
 * it for the assignee of a late case ({@code SupportReplyOverdue}). In-process today; when Support becomes its own
 * service this becomes a REST endpoint and callers swap their adapter for a REST client.
 */
public interface AgentContacts {

    /** The agent's name and email as of their last login; empty when there is no such agent. */
    Optional<AgentContact> contactOf(UUID agentId);
}
