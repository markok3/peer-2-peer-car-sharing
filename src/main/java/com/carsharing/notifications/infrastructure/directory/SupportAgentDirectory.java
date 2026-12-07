package com.carsharing.notifications.infrastructure.directory;

import com.carsharing.notifications.application.port.IAgentDirectory;
import com.carsharing.shared.domain.Email;
import com.carsharing.support.AgentContact;
import com.carsharing.support.AgentContacts;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer over Support's open host service {@link AgentContacts}: the only class in Notifications that
 * knows it; becomes a REST client when Support is split out.
 */
@Component
@RequiredArgsConstructor
public class SupportAgentDirectory implements IAgentDirectory {

    private final AgentContacts agents;

    @Override
    public Optional<Email> emailOf(UUID agentId) {
        return agents.contactOf(agentId)
                .map(AgentContact::email)
                .filter(Objects::nonNull)
                .filter(email -> !email.isBlank())
                .map(Email::new);
    }
}
