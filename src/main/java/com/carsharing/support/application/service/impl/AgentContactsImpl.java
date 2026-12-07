package com.carsharing.support.application.service.impl;

import com.carsharing.support.AgentContact;
import com.carsharing.support.AgentContacts;
import com.carsharing.support.domain.model.AgentId;
import com.carsharing.support.domain.repository.SupportAgentRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Support's open host service {@link AgentContacts}: answers from its own agents only. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AgentContactsImpl implements AgentContacts {

    private final SupportAgentRepository agents;

    @Override
    public Optional<AgentContact> contactOf(UUID agentId) {
        return agents.findById(new AgentId(agentId))
                .map(agent -> new AgentContact(agentId, agent.getDisplayName(), agent.getEmail()));
    }
}
