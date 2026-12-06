package com.carsharing.hosts.application.service.impl;

import com.carsharing.hosts.application.dto.AcceptAgreementRequest;
import com.carsharing.hosts.application.dto.ChangePayoutAccountRequest;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.application.mapper.HostAccountDtoMapper;
import com.carsharing.hosts.application.service.IHostAccountService;
import com.carsharing.hosts.domain.exception.HostAccountNotFoundException;
import com.carsharing.shared.domain.Email;
import com.carsharing.hosts.domain.model.HostAccount;
import com.carsharing.hosts.domain.model.HostId;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.hosts.domain.repository.HostAccountRepository;
import com.carsharing.shared.security.AuthenticatedUser;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Host account use cases. Maps requests to domain values and aggregates to responses (MapStruct);
 * the rules live in {@link HostAccount}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class HostAccountServiceImpl implements IHostAccountService {

    private final HostAccountRepository hosts;
    private final HostAccountDtoMapper mapper;
    private final Clock clock;

    @Override
    public HostAccountResponse linkLogin(AuthenticatedUser user) {
        HostId id = mapper.toHostId(user.id());
        PersonName name = mapper.toPersonName(user);
        Email email = mapper.toEmail(user);
        HostAccount host = hosts.findById(id)
                .map(existing -> {
                    existing.syncProfile(name, email);
                    return existing;
                })
                .orElseGet(() -> HostAccount.open(id, name, email));
        return mapper.toResponse(hosts.save(host));
    }

    @Override
    @Transactional(readOnly = true)
    public HostAccountResponse getMine(UUID me) {
        return getHost(me);
    }

    @Override
    public HostAccountResponse changePayoutAccount(UUID me, ChangePayoutAccountRequest request) {
        return change(me, host -> host.changePayoutAccount(mapper.toPayoutAccount(request)));
    }

    @Override
    public HostAccountResponse acceptAgreement(UUID me, AcceptAgreementRequest request) {
        return change(me, host -> host.acceptAgreement(request.version(), LocalDate.now(clock)));
    }

    @Override
    public HostAccountResponse activate(UUID me) {
        return change(me, HostAccount::activate);
    }

    @Override
    public HostAccountResponse closeMine(UUID me) {
        return change(me, HostAccount::close);
    }

    @Override
    @Transactional(readOnly = true)
    public HostAccountResponse getHost(UUID hostId) {
        return mapper.toResponse(load(hostId));
    }

    @Override
    public HostAccountResponse suspend(UUID hostId) {
        return change(hostId, HostAccount::suspend);
    }

    private HostAccountResponse change(UUID hostId, Consumer<HostAccount> change) {
        HostAccount host = load(hostId);
        change.accept(host);
        return mapper.toResponse(hosts.save(host));
    }

    private HostAccount load(UUID hostId) {
        HostId id = mapper.toHostId(hostId);
        return hosts.findById(id).orElseThrow(() -> new HostAccountNotFoundException(id));
    }
}
