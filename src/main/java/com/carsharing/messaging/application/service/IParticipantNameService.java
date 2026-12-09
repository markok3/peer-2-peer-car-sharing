package com.carsharing.messaging.application.service;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Keeps the local copies of renters' and hosts' names ({@code ParticipantName}) in step with the account owners' snapshot
 * events. Called only by event listeners; idempotent, the latest snapshot wins.
 */
public interface IParticipantNameService {

    void nameChanged(ParticipantRole role, UUID accountId, String firstName, String lastName, Instant changedAt);
}
