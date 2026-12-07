package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.port.AccountEvent;
import com.carsharing.balances.application.port.IPayoutGateway;
import com.carsharing.balances.application.service.IPayoutAccountService;
import com.carsharing.balances.application.service.IPayoutAccountWebhookService;
import com.carsharing.balances.domain.model.ProcessedPayoutEvent;
import com.carsharing.balances.domain.repository.ProcessedPayoutEventRepository;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Verified first (the adapter checks the signature on the raw body), then applied once: the event id is stored after
 * the account was re-read from the provider. Nothing from the event body is trusted but the ids. A redelivered event
 * only re-reads the account, which changes nothing.
 */
@Slf4j
@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class PayoutAccountWebhookServiceImpl implements IPayoutAccountWebhookService {

    private final IPayoutGateway gateway;
    private final IPayoutAccountService payoutAccounts;
    private final ProcessedPayoutEventRepository processed;
    private final Clock clock;
    private final TransactionTemplate transactions;

    public PayoutAccountWebhookServiceImpl(IPayoutGateway gateway, IPayoutAccountService payoutAccounts,
                                           ProcessedPayoutEventRepository processed, Clock clock,
                                           PlatformTransactionManager transactionManager) {
        this.gateway = gateway;
        this.payoutAccounts = payoutAccounts;
        this.processed = processed;
        this.clock = clock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Override
    public void receive(Map<String, String> headers, String body) {
        AccountEvent event = gateway.readAccountEvent(headers, body);
        if (Boolean.TRUE.equals(transactions.execute(status -> processed.existsById(event.eventId())))) {
            log.debug("Payout account event {} was already handled", event.eventId());
            return;
        }
        if (Objects.nonNull(event.account())) {
            payoutAccounts.refreshFromProvider(event.account());
        }
        try {
            transactions.executeWithoutResult(status -> processed.save(ProcessedPayoutEvent.of(event.eventId(),
                    event.type(), clock.instant())));
        } catch (DataIntegrityViolationException handledMeanwhile) {
            log.debug("Payout account event {} was handled at the same time", event.eventId());
        }
        log.info("Handled payout account event {} ({})", event.eventId(), event.type());
    }
}
