package com.carsharing.accounts.application.service.impl;

import com.carsharing.accounts.application.dto.HostAccountResponse;
import com.carsharing.accounts.application.dto.RegisterAccountRequest;
import com.carsharing.accounts.application.dto.RenameAccountRequest;
import com.carsharing.accounts.application.mapper.HostAccountDtoMapper;
import com.carsharing.accounts.application.service.IHostAccountService;
import com.carsharing.accounts.domain.exception.EmailAlreadyRegisteredException;
import com.carsharing.accounts.domain.exception.HostAccountNotFoundException;
import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.HostAccount;
import com.carsharing.accounts.domain.model.HostId;
import com.carsharing.accounts.domain.repository.HostAccountRepository;
import com.carsharing.shared.application.DomainEventPublisher;
import com.carsharing.shared.domain.ForbiddenOperationException;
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
    private final DomainEventPublisher events;

    @Override
    public HostAccountResponse register(RegisterAccountRequest request) {
        Email email = mapper.toEmail(request);
        if (hosts.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }
        return mapper.toResponse(saveAndPublish(HostAccount.register(mapper.toPersonName(request), email)));
    }

    @Override
    @Transactional(readOnly = true)
    public HostAccountResponse getHost(UUID hostId) {
        return mapper.toResponse(load(mapper.toHostId(hostId)));
    }

    @Override
    public HostAccountResponse rename(UUID actor, UUID hostId, RenameAccountRequest request) {
        return changeOwn(actor, hostId, host -> host.rename(mapper.toPersonName(request)));
    }

    @Override
    public HostAccountResponse deactivate(UUID actor, UUID hostId) {
        return changeOwn(actor, hostId, HostAccount::deactivate);
    }

    private HostAccountResponse changeOwn(UUID actor, UUID hostId, Consumer<HostAccount> change) {
        if (!hostId.equals(actor)) {
            throw new ForbiddenOperationException("Hosts can only change their own account");
        }
        HostAccount host = load(mapper.toHostId(hostId));
        change.accept(host);
        return mapper.toResponse(saveAndPublish(host));
    }

    private HostAccount load(HostId id) {
        return hosts.findById(id).orElseThrow(() -> new HostAccountNotFoundException(id));
    }

    private HostAccount saveAndPublish(HostAccount host) {
        HostAccount saved = hosts.save(host);
        events.publishEventsOf(host);
        return saved;
    }
}
