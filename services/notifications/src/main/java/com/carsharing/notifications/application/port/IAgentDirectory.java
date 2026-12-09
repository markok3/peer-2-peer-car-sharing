package com.carsharing.notifications.application.port;

import com.carsharing.shared.domain.Email;
import java.util.Optional;
import java.util.UUID;

/** Notifications' own port: where to reach a support agent (staff). Implemented over Support's open host service. */
public interface IAgentDirectory {

    /** The agent's email; empty when Support doesn't know the agent or has no email for them. */
    Optional<Email> emailOf(UUID agentId);
}
