package com.carsharing.support.application.service;

import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.SupportCaseId;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What happens in Support when Renters or Hosts suspend, terminate, reinstate or close an account: the account's
 * standing (support v6) and its cases still being handled. Used by the listener of their events; each step in its own
 * transaction and idempotent.
 */
public interface IRequesterAccountService {

    /** Support's copy of the account's standing; {@code false} when the event was older than what Support knows. */
    boolean standingChanged(RequesterKind kind, UUID accountId, RequesterAccountState state, UUID decidedBy,
                            Instant appealUntil, Instant at);

    /** The account was reinstated; {@code false} when the event was older than what Support knows. */
    boolean reinstated(RequesterKind kind, UUID accountId, Instant at);

    /** The owner published the account's contact (migration step 0b): Support keeps its name and email. */
    void contactChanged(RequesterKind kind, UUID accountId, String firstName, String lastName, String email,
                        Instant at);

    List<SupportCaseId> activeCasesOf(RequesterKind kind, UUID accountId);

    void accountChanged(SupportCaseId id, RequesterAccountState state, UUID decidedBy);

    void accountReinstated(SupportCaseId id);
}
