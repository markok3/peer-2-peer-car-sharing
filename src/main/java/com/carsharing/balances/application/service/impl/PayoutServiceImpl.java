package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.dto.PayoutResponse;
import com.carsharing.balances.application.mapper.BalancesDtoMapper;
import com.carsharing.balances.application.port.IPayoutGateway;
import com.carsharing.balances.application.port.TransferResult;
import com.carsharing.balances.application.service.ILedgerService;
import com.carsharing.balances.application.service.IPayoutAccountService;
import com.carsharing.balances.application.service.IPayoutService;
import com.carsharing.balances.domain.enums.EarningStatus;
import com.carsharing.balances.domain.model.HostBalance;
import com.carsharing.balances.domain.model.HostBalanceId;
import com.carsharing.balances.domain.model.HostEarning;
import com.carsharing.balances.domain.model.HostEarningId;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.JournalEntry;
import com.carsharing.balances.domain.model.Payout;
import com.carsharing.balances.domain.model.PayoutAccount;
import com.carsharing.balances.domain.model.PayoutId;
import com.carsharing.balances.domain.repository.HostBalanceRepository;
import com.carsharing.balances.domain.repository.HostEarningRepository;
import com.carsharing.balances.domain.repository.PayoutAccountRepository;
import com.carsharing.balances.domain.repository.PayoutRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Two phases around the provider, never inside a database transaction: (1) store the payout and its attempt (the
 * idempotency key) with the host's balance locked, (2) ask the provider, (3) store its answer with the ledger entry.
 * A crash between (1) and (3) leaves the payout {@code REQUESTED}; the next run sends it again with the same key,
 * so the provider answers with the same transfer instead of sending the money twice.
 */
@Slf4j
@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class PayoutServiceImpl implements IPayoutService {

    private final HostEarningRepository earnings;
    private final PayoutRepository payouts;
    private final PayoutAccountRepository accounts;
    private final HostBalanceRepository balances;
    private final IPayoutAccountService payoutAccounts;
    private final ILedgerService ledger;
    private final IPayoutGateway gateway;
    private final BalancesDtoMapper mapper;
    private final Clock clock;
    private final TransactionTemplate transactions;

    public PayoutServiceImpl(HostEarningRepository earnings, PayoutRepository payouts,
                             PayoutAccountRepository accounts, HostBalanceRepository balances,
                             IPayoutAccountService payoutAccounts, ILedgerService ledger, IPayoutGateway gateway,
                             BalancesDtoMapper mapper, Clock clock, PlatformTransactionManager transactionManager) {
        this.earnings = earnings;
        this.payouts = payouts;
        this.accounts = accounts;
        this.balances = balances;
        this.payoutAccounts = payoutAccounts;
        this.ledger = ledger;
        this.gateway = gateway;
        this.mapper = mapper;
        this.clock = clock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Override
    public List<HostEarningId> payable() {
        return inTransaction(earnings::findPayable);
    }

    @Override
    public void payOut(HostEarningId earningId) {
        Optional<HostEarning> earning = inTransaction(() -> earnings.findById(earningId)
                .filter(HostEarning::isPayable));
        if (earning.isEmpty()) {
            return;
        }
        HostId host = earning.get().getHostId();
        // Ready as we last knew it, and still ready now (re-read from the provider before money moves).
        if (!payoutAccounts.isReady(host.value()) || !payoutAccounts.confirmReady(host)) {
            log.info("Earning {} waits: the payout account of host {} isn't ready", earningId, host);
            return;
        }
        Optional<Payout> toSend = inTransaction(() -> prepare(earningId));
        if (toSend.isEmpty()) {
            return;
        }
        Payout payout = toSend.get();
        TransferResult result = gateway.transfer(payout.getId(), payout.idempotencyKey(), payout.getDestination(),
                payout.getAmountMinor(), payout.getCurrency(), payout.getSource(), earning.get().getTripPaymentId());
        inTransaction(() -> finish(payout.getId(), result));
    }

    /** Phase 1: the payout and its attempt, with the host's balance locked so two payouts never share money. */
    private Optional<Payout> prepare(HostEarningId earningId) {
        HostEarning earning = earnings.findById(earningId).orElseThrow();
        if (!earning.isPayable()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        Optional<Payout> existing = payouts.findByEarningId(earningId);
        if (existing.isPresent()) {
            Payout payout = existing.get();
            if (!payout.canBeSent()) {
                log.warn("Payout {} of earning {} can't be sent again ({}); staff must look at it", payout.getId(),
                        earningId, payout.getStatus());
                return Optional.empty();
            }
            payout.startAttempt();
            return Optional.of(payouts.save(payout));
        }
        HostBalance balance = balances.findForUpdateById(HostBalanceId.of(earning.getHostId(), earning.getCurrency()))
                .orElseThrow();
        if (balance.isFrozen()) {
            log.info("Payouts of host {} are stopped; earning {} waits", earning.getHostId(), earningId);
            return Optional.empty();
        }
        PayoutAccount account = accounts.findById(earning.getHostId()).orElseThrow();
        account.ensureCanReceivePayouts();
        // Money other payouts of this host already took but that is not booked yet (sent next run) is not free.
        long free = Math.max(0, balance.payableMinor() - payouts.openAmountOf(earning.getHostId()));
        long amount = Math.min(earning.remainingNetMinor(), free);
        if (amount == 0) {
            // The host owed at least this much: the earning paid it back, nothing is sent.
            payouts.save(Payout.offset(PayoutId.newId(), earning, now));
            earning.paidOut(now);
            earnings.save(earning);
            return Optional.empty();
        }
        Payout payout = Payout.request(PayoutId.newId(), earning, account.getReference(), amount, now);
        payout.startAttempt();
        return Optional.of(payouts.save(payout));
    }

    /** Phase 3: the provider's answer; a sent payout moves the money out of the host's available balance. */
    private Payout finish(PayoutId payoutId, TransferResult result) {
        Payout payout = payouts.findById(payoutId).orElseThrow();
        Instant now = clock.instant();
        if (!result.sent()) {
            log.warn("Payout {} refused (attempt {}): {}", payoutId, payout.getAttempts(), result.failureReason());
            payout.failed(result.failureReason(), now);
            return payouts.save(payout);
        }
        payout.sent(result.transfer(), now);
        HostEarning earning = earnings.findById(payout.getEarningId()).orElseThrow();
        if (earning.getStatus() == EarningStatus.AVAILABLE) {
            earning.paidOut(now);
            earnings.save(earning);
        } else {
            // Refunded while the transfer was on its way: the money is sent, the ledger records it (the host owes).
            log.warn("Earning {} changed to {} while payout {} was sent", earning.getId(), earning.getStatus(),
                    payoutId);
        }
        ledger.record(JournalEntry.payoutSent(payout.getHostId(), payout.getBookingId(), payoutId.value(),
                earning.getId().value(), payout.getAmountMinor(), payout.getCurrency(), result.transfer().value(),
                now));
        return payouts.save(payout);
    }

    @Override
    public List<PayoutResponse> mine(UUID hostId) {
        HostId host = new HostId(hostId);
        return inTransaction(() -> {
            Map<HostEarningId, HostEarning> trips = earnings.findTop100ByHostIdOrderByChargedAtDesc(host).stream()
                    .collect(Collectors.toMap(HostEarning::getId, Function.identity()));
            return payouts.findTop100ByHostIdOrderByRequestedAtDesc(host).stream()
                    .map(payout -> mapper.toResponse(payout, trips.get(payout.getEarningId())))
                    .toList();
        });
    }

    private <T> T inTransaction(Supplier<T> work) {
        return Objects.requireNonNull(transactions.execute(status -> work.get()));
    }
}
