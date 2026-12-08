package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.JournalEntry;
import com.carsharing.balances.domain.model.JournalEntryId;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** The ledger: entries are only ever added (no update, no delete; a database trigger refuses both). */
public interface JournalEntryRepository extends Repository<JournalEntry, JournalEntryId> {

    JournalEntry save(JournalEntry entry);

    /** The fact with this key is already in the ledger. */
    boolean existsByIdempotencyKey(String idempotencyKey);

    /** A ledger fact is about this provider object. */
    boolean existsByProviderReference(String providerReference);

    /** A host's balance in one currency as its postings add up (credit balances positive, as the host sees them). */
    @Query(value = """
            select coalesce(-sum(p.amount_minor) filter (where p.account = 'HOST_PENDING:' || cast(:host as text)), 0)
                       as pendingMinor,
                   coalesce(-sum(p.amount_minor) filter (where p.account = 'HOST_AVAILABLE:' || cast(:host as text)), 0)
                       as availableMinor,
                   coalesce(sum(p.amount_minor) filter (where p.account = 'HOST_DISPUTED:' || cast(:host as text)), 0)
                       as disputedMinor,
                   coalesce(sum(p.amount_minor) filter (where p.account = 'HOST_AVAILABLE:' || cast(:host as text)
                       and e.type = 'PAYOUT_SENT'), 0) as paidOutMinor
            from balances.postings p
            join balances.journal_entries e on e.id = p.entry_id
            where e.currency = :currency
              and p.account in ('HOST_PENDING:' || cast(:host as text), 'HOST_AVAILABLE:' || cast(:host as text),
                                'HOST_DISPUTED:' || cast(:host as text))
            """, nativeQuery = true)
    LedgerTotalsView totalsOf(UUID host, String currency);

    /**
     * What the ledger moved at the provider for one provider object: its facts' postings on {@code PROVIDER_CLEARING}
     * (the provider's fees are booked apart and not counted).
     */
    @Query(value = """
            select coalesce(sum(p.amount_minor), 0)
            from balances.postings p
            join balances.journal_entries e on e.id = p.entry_id
            where e.provider_ref = :reference and e.type <> 'PROVIDER_FEE' and p.account = 'PROVIDER_CLEARING'
            """, nativeQuery = true)
    long clearingOf(String reference);

    /**
     * Provider objects of charges, refunds and payouts booked in {@code [from, to)}, which the provider must have a
     * record of (disputes are left out: an inquiry moves no money at the provider).
     */
    @Query(value = """
            select distinct e.provider_ref from balances.journal_entries e
            where e.provider_ref is not null and e.type in ('TRIP_CHARGED', 'TRIP_REFUNDED', 'GOODWILL_REFUNDED', 'PAYOUT_SENT',
                                                       'CLAIM_PAID', 'CLAIM_RECOVERED', 'DEPOSIT_CAPTURED',
                                                       'DEPOSIT_REFUNDED')
              and e.occurred_at >= :from and e.occurred_at < :to
            """, nativeQuery = true)
    List<String> providerObjectsBooked(Instant from, Instant to);

    /** A host balance as the ledger adds it up (native query projection). */
    interface LedgerTotalsView {
        long getPendingMinor();

        long getAvailableMinor();

        long getDisputedMinor();

        long getPaidOutMinor();
    }
}
