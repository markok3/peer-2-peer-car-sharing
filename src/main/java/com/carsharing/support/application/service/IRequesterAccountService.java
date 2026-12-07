package com.carsharing.support.application.service;

import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.SupportCaseId;
import java.util.List;
import java.util.UUID;

/**
 * What happens to an account's cases when its owner (Renters or Hosts) suspends or closes it. Used by the listener
 * only: it lists the cases, then updates them one by one, each in its own transaction.
 */
public interface IRequesterAccountService {

    /** The account's cases still being handled. */
    List<SupportCaseId> activeCasesOf(RequesterKind kind, UUID accountId);

    void accountChanged(SupportCaseId id, RequesterAccountState state);
}
