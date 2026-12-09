package com.carsharing.claims.application.service;

import com.carsharing.claims.domain.enums.Party;
import java.time.Instant;
import java.util.UUID;

/**
 * Keeps the local copies of renters' and hosts' names ({@code PartyName}) in step with the account owners' snapshot
 * events. Called only by event listeners; idempotent, the latest snapshot wins.
 */
public interface IPartyNameService {

    void nameChanged(Party party, UUID accountId, String firstName, String lastName, Instant changedAt);
}
