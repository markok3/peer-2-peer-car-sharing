package com.carsharing.claims.application.service.impl;

import com.carsharing.claims.application.service.IPartyNameService;
import com.carsharing.claims.domain.enums.Party;
import com.carsharing.claims.domain.model.PartyName;
import com.carsharing.claims.domain.model.PartyNameId;
import com.carsharing.claims.domain.repository.PartyNameRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps the local name copies (see {@link IPartyNameService}). */
@Service
@Transactional
@RequiredArgsConstructor
public class PartyNameServiceImpl implements IPartyNameService {

    private final PartyNameRepository names;

    @Override
    public void nameChanged(Party party, UUID accountId, String firstName, String lastName, Instant changedAt) {
        PartyName name = names.findById(PartyNameId.of(party, accountId))
                .map(known -> {
                    known.changed(firstName, lastName, changedAt);
                    return known;
                })
                .orElseGet(() -> PartyName.copied(party, accountId, firstName, lastName, changedAt));
        names.save(name);
    }
}
