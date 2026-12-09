package com.carsharing.notifications.domain.repository;

import com.carsharing.notifications.domain.model.AgentContact;
import com.carsharing.notifications.domain.model.AgentId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of Notifications' copies of support agents' contacts. */
public interface AgentContactRepository extends Repository<AgentContact, AgentId> {

    AgentContact save(AgentContact contact);

    Optional<AgentContact> findById(AgentId id);
}
