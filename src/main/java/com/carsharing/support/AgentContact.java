package com.carsharing.support;

import java.util.UUID;

/** How to reach a support agent ({@link AgentContacts}). */
public record AgentContact(UUID agentId, String name, String email) {
}
