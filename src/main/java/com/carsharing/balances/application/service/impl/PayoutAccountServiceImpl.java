package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.dto.OnboardingSessionResponse;
import com.carsharing.balances.application.dto.PayoutAccountResponse;
import com.carsharing.balances.application.mapper.BalancesDtoMapper;
import com.carsharing.balances.application.port.IPayoutGateway;
import com.carsharing.balances.application.port.PayoutAccountState;
import com.carsharing.balances.application.service.IPayoutAccountService;
import com.carsharing.balances.domain.model.GatewayReference;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.PayoutAccount;
import com.carsharing.balances.domain.model.PayoutHost;
import com.carsharing.balances.domain.repository.PayoutAccountRepository;
import com.carsharing.balances.domain.repository.PayoutHostRepository;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Provider calls never run inside a database transaction: the provider is asked first (idempotent: one account per
 * host), then its answer is stored in a short transaction of its own. A lost race with a webhook is retried.
 */
@Slf4j
@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class PayoutAccountServiceImpl implements IPayoutAccountService {

    private static final int ATTEMPTS = 3;

    private final PayoutAccountRepository accounts;
    private final IPayoutGateway gateway;
    private final PayoutHostRepository payoutHosts;
    private final BalancesDtoMapper mapper;
    private final Clock clock;
    private final TransactionTemplate transactions;

    public PayoutAccountServiceImpl(PayoutAccountRepository accounts, IPayoutGateway gateway,
                                    PayoutHostRepository payoutHosts,
                                    BalancesDtoMapper mapper, Clock clock,
                                    PlatformTransactionManager transactionManager) {
        this.accounts = accounts;
        this.gateway = gateway;
        this.payoutHosts = payoutHosts;
        this.mapper = mapper;
        this.clock = clock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Override
    public PayoutAccountResponse mine(UUID hostId) {
        return respond(find(new HostId(hostId)));
    }

    @Override
    public PayoutAccountResponse open(UUID hostId) {
        return respond(Optional.of(openIfMissing(new HostId(hostId))));
    }

    @Override
    public OnboardingSessionResponse startOnboarding(UUID hostId) {
        PayoutAccount account = openIfMissing(new HostId(hostId));
        return new OnboardingSessionResponse(gateway.provider(), gateway.startOnboardingSession(account.getReference()));
    }

    @Override
    public PayoutAccountResponse refresh(UUID hostId) {
        HostId host = new HostId(hostId);
        Optional<PayoutAccount> account = find(host);
        if (account.isEmpty()) {
            return respond(account);
        }
        return respond(Optional.of(apply(host, gateway.readAccount(account.get().getReference()))));
    }

    @Override
    public void refreshFromProvider(GatewayReference reference) {
        Optional<PayoutAccount> account = inTransaction(() -> accounts.findByReference(reference));
        if (account.isEmpty()) {
            log.info("Provider event about unknown payout account {}; ignored", reference);
            return;
        }
        apply(account.get().getId(), gateway.readAccount(reference));
    }

    @Override
    public boolean confirmReady(HostId host) {
        return find(host).map(account -> apply(host, gateway.readAccount(account.getReference())).isReady())
                .orElse(false);
    }

    @Override
    public boolean isReady(UUID hostId) {
        return find(new HostId(hostId)).map(PayoutAccount::isReady).orElse(false);
    }

    /** The host's account, opened at the provider (once: the same host always gets the same account) if missing. */
    private PayoutAccount openIfMissing(HostId host) {
        Optional<PayoutAccount> existing = find(host);
        if (existing.isPresent()) {
            return existing.get();
        }
        String email = payoutHosts.findById(host).map(PayoutHost::getEmail).orElse(null);
        PayoutAccountState state = gateway.openAccount(host, email);
        try {
            inTransaction(() -> accounts.save(PayoutAccount.open(host, state.account(), clock.instant())));
        } catch (DataIntegrityViolationException openedMeanwhile) {
            log.info("Payout account of host {} was opened at the same time", host);
        }
        return apply(host, state);
    }

    /** Stores what the provider says, retrying if a webhook changed the account meanwhile. */
    private PayoutAccount apply(HostId host, PayoutAccountState state) {
        for (int attempt = 1; ; attempt++) {
            try {
                return inTransaction(() -> {
                    PayoutAccount account = accounts.findById(host).orElseThrow();
                    account.update(state.transfersActive(), state.requirementsDue(), clock.instant());
                    return accounts.save(account);
                });
            } catch (ObjectOptimisticLockingFailureException concurrent) {
                if (attempt >= ATTEMPTS) {
                    throw concurrent;
                }
            }
        }
    }

    private Optional<PayoutAccount> find(HostId host) {
        return inTransaction(() -> accounts.findById(host));
    }

    private PayoutAccountResponse respond(Optional<PayoutAccount> account) {
        return mapper.toResponse(account.orElse(null), gateway.provider());
    }

    private <T> T inTransaction(java.util.function.Supplier<T> work) {
        return Objects.requireNonNull(transactions.execute(status -> work.get()));
    }
}
