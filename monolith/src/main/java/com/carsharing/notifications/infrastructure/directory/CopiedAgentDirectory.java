package com.carsharing.notifications.infrastructure.directory;

import com.carsharing.notifications.application.port.IAgentDirectory;
import com.carsharing.notifications.domain.model.AgentContact;
import com.carsharing.notifications.domain.model.AgentId;
import com.carsharing.notifications.domain.repository.AgentContactRepository;
import com.carsharing.shared.domain.Email;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link IAgentDirectory} from Notifications' own copy of support agents' contacts ({@link AgentContact},
 * migration step 0b). Notifications no longer asks Support.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CopiedAgentDirectory implements IAgentDirectory {

    private final AgentContactRepository agents;

    @Override
    public Optional<Email> emailOf(UUID agentId) {
        return agents.findById(new AgentId(agentId))
                .map(AgentContact::getEmail)
                .filter(Objects::nonNull)
                .filter(email -> !email.isBlank())
                .map(Email::new);
    }
}
