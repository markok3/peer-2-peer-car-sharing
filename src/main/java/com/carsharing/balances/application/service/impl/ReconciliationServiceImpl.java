package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.port.IProviderStatement;
import com.carsharing.balances.application.port.StatementLine;
import com.carsharing.balances.application.service.ILedgerService;
import com.carsharing.balances.application.service.IReconciliationService;
import com.carsharing.balances.domain.model.HostBalance;
import com.carsharing.balances.domain.model.HostBalanceId;
import com.carsharing.balances.domain.model.JournalEntry;
import com.carsharing.balances.domain.model.LedgerTotals;
import com.carsharing.balances.domain.model.ProviderTransaction;
import com.carsharing.balances.domain.model.ReconciliationIssue;
import com.carsharing.balances.domain.model.ReconciliationRun;
import com.carsharing.balances.domain.model.ReconciliationRunId;
import com.carsharing.balances.domain.repository.HostBalanceRepository;
import com.carsharing.balances.domain.repository.JournalEntryRepository;
import com.carsharing.balances.domain.repository.ProviderTransactionRepository;
import com.carsharing.balances.domain.repository.ReconciliationRunRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Three checks, each step in its own short transaction and the provider read outside any:
 * <ol>
 *   <li><b>Balances against the ledger</b>: each host balance, locked, against the sums of its postings; one that
 *       disagrees is rebuilt from the ledger and reported.</li>
 *   <li><b>The provider's fees into the ledger</b>: each new provider record is copied once
 *       ({@code provider_transactions}) and its fee booked as a {@code PROVIDER_FEE} entry.</li>
 *   <li><b>Ledger against the provider</b>: for every charge, refund, transfer and dispute the provider moved money
 *       for, the money of all its records against the ledger's {@code PROVIDER_CLEARING} postings for that object;
 *       and every charge, refund and payout the ledger booked must have a provider record.</li>
 * </ol>
 * Webhooks and jobs may still be booking the last hour, so a window ends an hour ago.
 */
@Slf4j
@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class ReconciliationServiceImpl implements IReconciliationService {

    /** How far back the first run looks. */
    static final Duration FIRST_LOOKBACK = Duration.ofDays(2);

    /** At most this much is reconciled in one run (a long pause catches up over several days). */
    static final Duration MAX_WINDOW = Duration.ofDays(7);

    /** Records younger than this are left for the next run (their ledger facts may still be on their way). */
    static final Duration SETTLE_DELAY = Duration.ofHours(1);

    private final HostBalanceRepository balances;
    private final JournalEntryRepository entries;
    private final ProviderTransactionRepository providerTransactions;
    private final ReconciliationRunRepository runs;
    private final ILedgerService ledger;
    private final IProviderStatement statement;
    private final Clock clock;
    private final TransactionTemplate transactions;

    public ReconciliationServiceImpl(HostBalanceRepository balances, JournalEntryRepository entries,
                                     ProviderTransactionRepository providerTransactions,
                                     ReconciliationRunRepository runs, ILedgerService ledger,
                                     IProviderStatement statement, Clock clock,
                                     PlatformTransactionManager transactionManager) {
        this.balances = balances;
        this.entries = entries;
        this.providerTransactions = providerTransactions;
        this.runs = runs;
        this.ledger = ledger;
        this.statement = statement;
        this.clock = clock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Override
    public Optional<UUID> reconcile() {
        Instant now = clock.instant();
        Instant settled = now.minus(SETTLE_DELAY);
        Instant from = inTransaction(() -> runs.findTopByFinishedAtIsNotNullOrderByWindowToDesc()
                .map(ReconciliationRun::getWindowTo)
                .orElse(settled.minus(FIRST_LOOKBACK)));
        if (!from.isBefore(settled)) {
            return Optional.empty();
        }
        Instant to = Duration.between(from, settled).compareTo(MAX_WINDOW) > 0 ? from.plus(MAX_WINDOW) : settled;
        ReconciliationRun run = save(ReconciliationRun.start(ReconciliationRunId.newId(), from, to,
                statement.provider(), now));

        for (HostBalanceId id : inTransaction(balances::findAllIds)) {
            checkBalance(run, id);
        }
        if (statement.hasRecords()) {
            List<StatementLine> lines = statement.lines(from, to);
            lines.forEach(line -> inTransaction(() -> importLine(run, line)));
            compareWithLedger(run, lines);
            checkProviderHasBooked(run, from, to);
        }
        run.finish(clock.instant());
        ReconciliationRun finished = save(run);
        report(finished);
        return Optional.of(finished.getId().value());
    }

    /** A host's running balance against the ledger, with the balance locked so no entry lands in between. */
    private void checkBalance(ReconciliationRun run, HostBalanceId id) {
        inTransaction(() -> {
            HostBalance balance = balances.findForUpdateById(id).orElseThrow();
            JournalEntryRepository.LedgerTotalsView sums = entries.totalsOf(id.hostId(), id.currency());
            LedgerTotals fromLedger = new LedgerTotals(sums.getPendingMinor(), sums.getAvailableMinor(),
                    sums.getDisputedMinor(), sums.getPaidOutMinor());
            LedgerTotals before = balance.totals();
            boolean rebuilt = balance.rebuild(fromLedger);
            if (rebuilt) {
                balances.save(balance);
            }
            run.balanceChecked(rebuilt, id, before, fromLedger);
            return rebuilt;
        });
    }

    /** Copies a provider record once and books the provider's fee on it. */
    private StatementLine importLine(ReconciliationRun run, StatementLine line) {
        if (providerTransactions.existsById(line.reference())) {
            return line;
        }
        ProviderTransaction transaction = providerTransactions.save(ProviderTransaction.imported(line.reference(),
                line.source(), line.category(), line.amountMinor(), line.feeMinor(), line.currency(),
                line.occurredAt(), clock.instant()));
        long fee = transaction.providerFeeMinor();
        boolean feeBooked = fee != 0 && ledger.record(JournalEntry.providerFee(transaction.getId(), fee,
                transaction.getCurrency(), transaction.getOccurredAt()));
        run.transactionImported(feeBooked);
        return line;
    }

    /** Every provider object the window's records moved money for, all its records against the ledger. */
    private void compareWithLedger(ReconciliationRun run, List<StatementLine> lines) {
        Map<String, String> objects = new LinkedHashMap<>();
        lines.stream()
                .filter(line -> Objects.nonNull(line.source())
                        && ProviderTransaction.MATCHED_CATEGORIES.contains(line.category()))
                .forEach(line -> objects.putIfAbsent(line.source(), line.currency().toUpperCase(Locale.ROOT)));
        objects.forEach((object, currency) -> inTransaction(() -> {
            long provider = providerTransactions.sumBySource(object, ProviderTransaction.MATCHED_CATEGORIES);
            Long booked = entries.existsByProviderReference(object) ? entries.clearingOf(object) : null;
            run.compared(object, provider, booked, currency);
            return object;
        }));
    }

    /** Charges, refunds and payouts the ledger booked in the window must have a provider record. */
    private void checkProviderHasBooked(ReconciliationRun run, Instant from, Instant to) {
        for (String object : inTransaction(() -> entries.providerObjectsBooked(from, to))) {
            inTransaction(() -> {
                if (!providerTransactions.existsBySource(object)) {
                    run.missingAtProvider(object, entries.clearingOf(object), null);
                }
                return object;
            });
        }
    }

    private void report(ReconciliationRun run) {
        log.info("Reconciliation {} ({} to {}, {}): {} balances, {} new provider records, {} fees booked, {} matched, "
                        + "{} findings", run.getId(), run.getWindowFrom(), run.getWindowTo(), run.getProvider(),
                run.getBalancesChecked(), run.getTransactionsImported(), run.getFeesBooked(), run.getObjectsMatched(),
                run.getIssues().size() + run.getIssuesDropped());
        for (ReconciliationIssue issue : run.getIssues()) {
            log.warn("Reconciliation {}: {} {} (expected {}, found {} {}): {}", run.getId(), issue.kind(),
                    issue.reference(), issue.expectedMinor(), issue.actualMinor(),
                    Objects.requireNonNullElse(issue.currency(), ""), issue.detail());
        }
    }

    private ReconciliationRun save(ReconciliationRun run) {
        return inTransaction(() -> runs.save(run));
    }

    private <T> T inTransaction(Supplier<T> work) {
        return Objects.requireNonNull(transactions.execute(status -> work.get()));
    }
}
