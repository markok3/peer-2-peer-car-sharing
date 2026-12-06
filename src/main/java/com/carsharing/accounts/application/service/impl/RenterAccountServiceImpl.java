package com.carsharing.accounts.application.service.impl;

import com.carsharing.accounts.application.dto.RegisterAccountRequest;
import com.carsharing.accounts.application.dto.RenameAccountRequest;
import com.carsharing.accounts.application.dto.RenterAccountResponse;
import com.carsharing.accounts.application.dto.SubmitDriverLicenseRequest;
import com.carsharing.accounts.application.mapper.RenterAccountDtoMapper;
import com.carsharing.accounts.application.service.IRenterAccountService;
import com.carsharing.accounts.domain.exception.EmailAlreadyRegisteredException;
import com.carsharing.accounts.domain.exception.RenterAccountNotFoundException;
import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.RenterAccount;
import com.carsharing.accounts.domain.model.RenterId;
import com.carsharing.accounts.domain.repository.RenterAccountRepository;
import com.carsharing.shared.application.DomainEventPublisher;
import com.carsharing.shared.domain.ForbiddenOperationException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Renter account use cases. Maps requests to domain values and aggregates to responses (MapStruct);
 * the rules live in {@link RenterAccount}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class RenterAccountServiceImpl implements IRenterAccountService {

    private final RenterAccountRepository renters;
    private final RenterAccountDtoMapper mapper;
    private final DomainEventPublisher events;
    private final Clock clock;

    @Override
    public RenterAccountResponse register(RegisterAccountRequest request) {
        Email email = mapper.toEmail(request);
        if (renters.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }
        return mapper.toResponse(saveAndPublish(RenterAccount.register(mapper.toPersonName(request), email)));
    }

    @Override
    @Transactional(readOnly = true)
    public RenterAccountResponse getRenter(UUID renterId) {
        return mapper.toResponse(load(mapper.toRenterId(renterId)));
    }

    @Override
    public RenterAccountResponse rename(UUID actor, UUID renterId, RenameAccountRequest request) {
        return changeOwn(actor, renterId, renter -> renter.rename(mapper.toPersonName(request)));
    }

    @Override
    public RenterAccountResponse submitDriverLicense(UUID actor, UUID renterId, SubmitDriverLicenseRequest request) {
        return changeOwn(actor, renterId, renter -> renter.submitDriverLicense(request.number(), request.issuedOn(),
                request.expiresOn(), today()));
    }

    @Override
    public RenterAccountResponse verifyDriverLicense(UUID renterId) {
        RenterAccount renter = load(mapper.toRenterId(renterId));
        renter.verifyDriverLicense(today());
        return mapper.toResponse(saveAndPublish(renter));
    }

    @Override
    public RenterAccountResponse deactivate(UUID actor, UUID renterId) {
        return changeOwn(actor, renterId, RenterAccount::deactivate);
    }

    private RenterAccountResponse changeOwn(UUID actor, UUID renterId, Consumer<RenterAccount> change) {
        if (!renterId.equals(actor)) {
            throw new ForbiddenOperationException("Renters can only change their own account");
        }
        RenterAccount renter = load(mapper.toRenterId(renterId));
        change.accept(renter);
        return mapper.toResponse(saveAndPublish(renter));
    }

    private RenterAccount load(RenterId id) {
        return renters.findById(id).orElseThrow(() -> new RenterAccountNotFoundException(id));
    }

    private RenterAccount saveAndPublish(RenterAccount renter) {
        RenterAccount saved = renters.save(renter);
        events.publishEventsOf(renter);
        return saved;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
