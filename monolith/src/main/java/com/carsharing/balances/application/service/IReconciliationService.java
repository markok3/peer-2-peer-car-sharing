package com.carsharing.balances.application.service;

import java.util.Optional;
import java.util.UUID;

/**
 * The daily check that the hosts' balances, the ledger and the payment provider's records agree (payments plan v3,
 * slice 6). Findings are kept on the run (and logged) for staff; balances that disagree with the ledger are rebuilt
 * from it, because the ledger is the truth.
 */
public interface IReconciliationService {

    /**
     * Reconciles the provider records made since the last finished run (at most a few days back) up to an hour ago.
     *
     * @return the run, or empty when there is nothing new to reconcile yet
     */
    Optional<UUID> reconcile();
}
