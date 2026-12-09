package com.carsharing.notifications.application.service;

import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.notifications.domain.model.RecipientContact;
import java.time.Instant;
import java.util.UUID;

/**
 * Keeps Notifications' own copies of how to reach renters, hosts and support agents (migration step 0b) in step with
 * the owners' snapshot events. Called only by event listeners; idempotent, the latest snapshot wins.
 */
public interface IContactCopyService {

    void accountContactChanged(RecipientKind kind, UUID accountId, RecipientContact.Snapshot snapshot);

    void agentContactChanged(UUID agentId, String name, String email, Instant changedAt);
}
