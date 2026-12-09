package com.carsharing.notifications.application.service.impl;

import com.carsharing.notifications.application.service.IContactCopyService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.notifications.domain.model.AgentContact;
import com.carsharing.notifications.domain.model.AgentId;
import com.carsharing.notifications.domain.model.RecipientContact;
import com.carsharing.notifications.domain.model.RecipientContactId;
import com.carsharing.notifications.domain.repository.AgentContactRepository;
import com.carsharing.notifications.domain.repository.RecipientContactRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps Notifications' contact copies (see {@link IContactCopyService}). */
@Service
@Transactional
@RequiredArgsConstructor
public class ContactCopyServiceImpl implements IContactCopyService {

    private final RecipientContactRepository recipients;
    private final AgentContactRepository agents;

    @Override
    public void accountContactChanged(RecipientKind kind, UUID accountId, RecipientContact.Snapshot snapshot) {
        RecipientContact contact = recipients.findById(RecipientContactId.of(kind, accountId))
                .map(known -> {
                    known.changed(snapshot);
                    return known;
                })
                .orElseGet(() -> RecipientContact.copied(kind, accountId, snapshot));
        recipients.save(contact);
    }

    @Override
    public void agentContactChanged(UUID agentId, String name, String email, Instant changedAt) {
        AgentId id = new AgentId(agentId);
        AgentContact contact = agents.findById(id)
                .map(known -> {
                    known.changed(name, email, changedAt);
                    return known;
                })
                .orElseGet(() -> AgentContact.copied(id, name, email, changedAt));
        agents.save(contact);
    }
}
