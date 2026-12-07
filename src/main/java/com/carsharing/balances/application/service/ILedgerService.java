package com.carsharing.balances.application.service;

import com.carsharing.balances.domain.model.JournalEntry;

/** Books facts in the ledger and keeps the hosts' balances in step with it. */
public interface ILedgerService {

    /**
     * Adds the entry and applies it to the balances of the hosts it moves, in the caller's transaction (which must
     * exist), so the ledger and the balances commit together.
     *
     * @return {@code false} when an entry with the same idempotency key is already booked (nothing changes)
     */
    boolean record(JournalEntry entry);

    boolean isRecorded(String idempotencyKey);
}
