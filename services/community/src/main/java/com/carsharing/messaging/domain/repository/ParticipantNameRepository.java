package com.carsharing.messaging.domain.repository;

import com.carsharing.messaging.domain.model.ParticipantName;
import com.carsharing.messaging.domain.model.ParticipantNameId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of the local name copies ({@link ParticipantName}). Only the operations declared here exist. */
public interface ParticipantNameRepository extends Repository<ParticipantName, ParticipantNameId> {

    ParticipantName save(ParticipantName name);

    Optional<ParticipantName> findById(ParticipantNameId id);
}
