package com.carsharing.messaging.application.service.impl;

import com.carsharing.messaging.application.service.IParticipantNameService;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.model.ParticipantName;
import com.carsharing.messaging.domain.model.ParticipantNameId;
import com.carsharing.messaging.domain.repository.ParticipantNameRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps the local name copies (see {@link IParticipantNameService}). */
@Service
@Transactional
@RequiredArgsConstructor
public class ParticipantNameServiceImpl implements IParticipantNameService {

    private final ParticipantNameRepository names;

    @Override
    public void nameChanged(ParticipantRole role, UUID accountId, String firstName, String lastName, Instant changedAt) {
        ParticipantName name = names.findById(ParticipantNameId.of(role, accountId))
                .map(known -> {
                    known.changed(firstName, lastName, changedAt);
                    return known;
                })
                .orElseGet(() -> ParticipantName.copied(role, accountId, firstName, lastName, changedAt));
        names.save(name);
    }
}
