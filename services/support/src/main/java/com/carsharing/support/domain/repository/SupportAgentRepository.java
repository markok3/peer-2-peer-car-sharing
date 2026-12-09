package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.model.AgentId;
import com.carsharing.support.domain.model.SupportAgent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Agents are never deleted. Spring Data repository of the {@link SupportAgent} aggregate. */
public interface SupportAgentRepository extends Repository<SupportAgent, AgentId> {

    SupportAgent save(SupportAgent agent);

    Optional<SupportAgent> findById(AgentId id);

    List<SupportAgent> findAllByOrderByDisplayNameAsc();
}
