package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.JournalEntry;
import com.carsharing.balances.domain.model.JournalEntryId;
import org.springframework.data.repository.Repository;

/** The ledger: entries are only ever added (no update, no delete; a database trigger refuses both). */
public interface JournalEntryRepository extends Repository<JournalEntry, JournalEntryId> {

    JournalEntry save(JournalEntry entry);

    /** The fact with this key is already in the ledger. */
    boolean existsByIdempotencyKey(String idempotencyKey);
}
