package com.carsharing.balances.domain.model;

import com.carsharing.balances.domain.enums.EntryType;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: what the platform owes one host in one currency, as the host sees it (payments plan v3, section
 * 4.2): pending (trips not released yet), available (released, not sent; negative = the host owes us) and paid out.
 * The running total of the host's ledger accounts: changed only by applying a {@link JournalEntry}
 * ({@link #apply}); a reconciliation (slice 6) can always rebuild it from the postings.
 * <p>
 * Documented exception to one aggregate per transaction: an entry and the balances it moves commit together
 * ({@code LedgerServiceImpl.record}), so the balance never disagrees with the ledger.
 */
@Entity
@Table(name = "host_balances", schema = "balances")
@Audited
@AuditTable(value = "host_balances_aud", schema = "balances")
@SQLDelete(sql = "UPDATE balances.host_balances SET deleted = true, deleted_at = now() WHERE host_id = ? AND currency = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class HostBalance extends BaseAggregateRoot {

    @EmbeddedId
    private HostBalanceId id;

    /** The host's share of charged trips not released yet. */
    private long pendingMinor;

    /** Released and not sent yet; negative when the host owes the platform (a refund after a payout). */
    private long availableMinor;

    /** Sent to the host, ever. */
    private long paidOutMinor;

    private Instant lastEntryAt;

    /** Payouts are stopped (slice 6: disputes, staff). */
    private boolean frozen;

    private String frozenReason;

    /** A host's first balance in a currency: everything zero. */
    public static HostBalance open(HostBalanceId id) {
        HostBalance balance = new HostBalance();
        balance.id = Guard.notNull(id, "id");
        return balance;
    }

    /**
     * Applies an entry's postings on this host's accounts. Credit postings (−) increase what we owe the host.
     */
    public void apply(JournalEntry entry) {
        Guard.isTrue(entry.getCurrency().equals(id.currency()), "the entry is in another currency");
        HostId host = new HostId(id.hostId());
        LedgerAccount pending = LedgerAccount.hostPending(host);
        LedgerAccount available = LedgerAccount.hostAvailable(host);
        for (Posting posting : entry.getPostings()) {
            LedgerAccount account = posting.ledgerAccount();
            if (account.equals(pending)) {
                pendingMinor -= posting.amountMinor();
            } else if (account.equals(available)) {
                availableMinor -= posting.amountMinor();
                if (entry.getType() == EntryType.PAYOUT_SENT) {
                    paidOutMinor += posting.amountMinor();
                }
            }
        }
        this.lastEntryAt = entry.getOccurredAt();
    }

    /** What may be sent to the host now: the available balance, or nothing while they owe or payouts are stopped. */
    public long payableMinor() {
        return frozen ? 0 : Math.max(0, availableMinor);
    }

    /** What the host owes the platform (a refund after the money was sent), or 0. */
    public long debtMinor() {
        return Math.max(0, -availableMinor);
    }

    @Override
    public HostBalanceId getId() {
        return id;
    }
}
