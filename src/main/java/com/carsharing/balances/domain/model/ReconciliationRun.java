package com.carsharing.balances.domain.model;

import com.carsharing.balances.domain.enums.ReconciliationIssueKind;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

/**
 * Aggregate root: one daily check that the ledger, the hosts' balances and the payment provider's records agree
 * (payments plan v3, slice 6), over the window {@code [windowFrom, windowTo)} of provider records. Windows follow one
 * another: the next run starts where the last finished one ended.
 * <p>
 * Rules: a run only collects findings while it runs and is finished once; at most {@link #MAX_ISSUES} findings are
 * kept (the rest are counted), so a broken day can't grow it without end.
 */
@Entity
@Table(name = "reconciliation_runs", schema = "balances")
@Audited
@AuditTable(value = "reconciliation_runs_aud", schema = "balances")
@SQLDelete(sql = "UPDATE balances.reconciliation_runs SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ReconciliationRun extends BaseAggregateRoot {

    public static final int MAX_ISSUES = 500;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ReconciliationRunId id;

    private Instant windowFrom;

    private Instant windowTo;

    /** {@code fake} or {@code stripe}: with the fake provider only the balances are checked. */
    private String provider;

    private Instant startedAt;

    private Instant finishedAt;

    private int balancesChecked;

    private int transactionsImported;

    private int feesBooked;

    private int objectsMatched;

    /** Findings beyond {@link #MAX_ISSUES}, not kept. */
    private int issuesDropped;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "reconciliation_issues", schema = "balances", joinColumns = @JoinColumn(name = "run_id"))
    @OrderColumn(name = "line")
    @NotAudited
    private List<ReconciliationIssue> issues;

    private ReconciliationRun(ReconciliationRunId id, Instant windowFrom, Instant windowTo, String provider,
                              Instant now) {
        this.id = Guard.notNull(id, "id");
        this.windowFrom = Guard.notNull(windowFrom, "windowFrom");
        this.windowTo = Guard.notNull(windowTo, "windowTo");
        Guard.isTrue(windowFrom.isBefore(windowTo), "a reconciliation window must not be empty");
        this.provider = Guard.notBlank(provider, "provider");
        this.startedAt = Guard.notNull(now, "now");
        this.issues = new ArrayList<>();
    }

    public static ReconciliationRun start(ReconciliationRunId id, Instant windowFrom, Instant windowTo,
                                          String provider, Instant now) {
        return new ReconciliationRun(id, windowFrom, windowTo, provider, now);
    }

    public void balanceChecked(boolean rebuilt, HostBalanceId balance, LedgerTotals before, LedgerTotals ledger) {
        ensureRunning();
        balancesChecked++;
        if (rebuilt) {
            found(new ReconciliationIssue(ReconciliationIssueKind.BALANCE_REBUILT,
                    balance.hostId() + "/" + balance.currency(), ledger.availableMinor(), before.availableMinor(),
                    balance.currency(), "running total " + before + " rebuilt from the ledger " + ledger));
        }
    }

    public void transactionImported(boolean feeBooked) {
        ensureRunning();
        transactionsImported++;
        if (feeBooked) {
            feesBooked++;
        }
    }

    /**
     * The provider's and the ledger's money for one provider object, compared.
     *
     * @param ledgerMinor {@code null} when no ledger fact is about the object
     */
    public void compared(String providerObject, long providerMinor, Long ledgerMinor, String currency) {
        ensureRunning();
        if (Objects.isNull(ledgerMinor)) {
            found(new ReconciliationIssue(ReconciliationIssueKind.NOT_IN_LEDGER, providerObject, 0, providerMinor,
                    currency, "the provider moved money no ledger fact is about"));
        } else if (ledgerMinor != providerMinor) {
            found(new ReconciliationIssue(ReconciliationIssueKind.AMOUNT_MISMATCH, providerObject, ledgerMinor,
                    providerMinor, currency, "the ledger and the provider moved different amounts"));
        } else {
            objectsMatched++;
        }
    }

    public void missingAtProvider(String providerObject, long ledgerMinor, String currency) {
        ensureRunning();
        found(new ReconciliationIssue(ReconciliationIssueKind.NOT_AT_PROVIDER, providerObject, ledgerMinor, 0,
                currency, "the ledger booked money the provider has no record of"));
    }

    public void finish(Instant now) {
        ensureRunning();
        this.finishedAt = Guard.notNull(now, "now");
    }

    public boolean isFinished() {
        return Objects.nonNull(finishedAt);
    }

    public List<ReconciliationIssue> getIssues() {
        return Collections.unmodifiableList(issues);
    }

    private void found(ReconciliationIssue issue) {
        if (issues.size() >= MAX_ISSUES) {
            issuesDropped++;
            return;
        }
        issues.add(issue);
    }

    private void ensureRunning() {
        Guard.isTrue(!isFinished(), "reconciliation run " + id + " is already finished");
    }

    @Override
    public ReconciliationRunId getId() {
        return id;
    }
}
