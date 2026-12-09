package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.service.ILedgerService;
import com.carsharing.balances.domain.model.HostBalance;
import com.carsharing.balances.domain.model.HostBalanceId;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.JournalEntry;
import com.carsharing.balances.domain.repository.HostBalanceRepository;
import com.carsharing.balances.domain.repository.JournalEntryRepository;
import java.util.Comparator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The only place entries are added. An entry and the balances it moves are saved in one transaction (the documented
 * exception to one aggregate per transaction); the balance rows are locked, so entries of one host from different
 * events are applied one after the other.
 */
@Slf4j
@Service
public class LedgerServiceImpl implements ILedgerService {

    private final JournalEntryRepository entries;
    private final HostBalanceRepository balances;
    private final TransactionTemplate newTransaction;

    public LedgerServiceImpl(JournalEntryRepository entries, HostBalanceRepository balances,
                             PlatformTransactionManager transactionManager) {
        this.entries = entries;
        this.balances = balances;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean record(JournalEntry entry) {
        if (entries.existsByIdempotencyKey(entry.getIdempotencyKey())) {
            log.debug("Ledger entry {} is already booked", entry.getIdempotencyKey());
            return false;
        }
        entries.save(entry);
        // Always lock in the same order, so two entries moving the same hosts never wait on each other.
        entry.hosts().stream().sorted(Comparator.comparing(HostId::value)).forEach(host -> {
            HostBalance balance = lockedBalance(HostBalanceId.of(host, entry.getCurrency()));
            balance.apply(entry);
            balances.save(balance);
        });
        log.info("Booked ledger entry {} ({})", entry.getIdempotencyKey(), entry.getType());
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isRecorded(String idempotencyKey) {
        return entries.existsByIdempotencyKey(idempotencyKey);
    }

    /** The host's balance, opened (in its own transaction, so it is visible to the lock) the first time. */
    private HostBalance lockedBalance(HostBalanceId id) {
        return balances.findForUpdateById(id).orElseGet(() -> {
            try {
                newTransaction.executeWithoutResult(status -> balances.save(HostBalance.open(id)));
            } catch (DataIntegrityViolationException alreadyOpened) {
                log.debug("Balance {} was opened at the same time", id);
            }
            return balances.findForUpdateById(id).orElseThrow();
        });
    }
}
