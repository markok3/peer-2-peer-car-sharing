package com.carsharing.support.application.service.impl;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.support.application.dto.AgentResponse;
import com.carsharing.support.application.mapper.SupportDtoMapper;
import com.carsharing.support.application.service.ISupportAgentService;
import com.carsharing.support.domain.model.AgentId;
import com.carsharing.support.domain.model.Assignee;
import com.carsharing.support.domain.model.SupportAgent;
import com.carsharing.support.domain.repository.SupportAgentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Links staff logins to support agents (idempotent, like the renters' and hosts' {@code PUT /me}). */
@Service
@Transactional
@RequiredArgsConstructor
public class SupportAgentServiceImpl implements ISupportAgentService {

    private final SupportAgentRepository agents;
    private final SupportDtoMapper mapper;
    private final Clock clock;

    @Override
    public AgentResponse linkMe(AuthenticatedUser staff) {
        Assignee me = mapper.toActingAgent(staff);
        Instant now = clock.instant();
        AgentId id = new AgentId(me.agentId());
        SupportAgent agent = agents.findById(id)
                .map(known -> {
                    known.seen(me.name(), staff.email(), now);
                    return known;
                })
                .orElseGet(() -> SupportAgent.link(id, me.name(), staff.email(), now));
        return mapper.toAgent(agents.save(agent));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentResponse> all() {
        return mapper.toAgents(agents.findAllByOrderByDisplayNameAsc());
    }
}
