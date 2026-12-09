package com.carsharing.claims.domain.repository;

import com.carsharing.claims.domain.model.PartyName;
import com.carsharing.claims.domain.model.PartyNameId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of the local name copies ({@link PartyName}). Only the operations declared here exist. */
public interface PartyNameRepository extends Repository<PartyName, PartyNameId> {

    PartyName save(PartyName name);

    Optional<PartyName> findById(PartyNameId id);
}
