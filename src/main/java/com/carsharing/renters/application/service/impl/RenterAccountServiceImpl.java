package com.carsharing.renters.application.service.impl;

import com.carsharing.renters.application.dto.RenterAccountResponse;
import com.carsharing.renters.application.dto.SubmitDriverLicenseRequest;
import com.carsharing.renters.application.mapper.RenterAccountDtoMapper;
import com.carsharing.renters.application.service.IRenterAccountService;
import com.carsharing.renters.domain.exception.RenterAccountNotFoundException;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.renters.domain.model.RenterAccount;
import com.carsharing.renters.domain.model.RenterId;
import com.carsharing.renters.domain.repository.RenterAccountRepository;
import com.carsharing.shared.security.AuthenticatedUser;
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
    private final Clock clock;

    @Override
    public RenterAccountResponse linkLogin(AuthenticatedUser user) {
        RenterId id = mapper.toRenterId(user.id());
        PersonName name = mapper.toPersonName(user);
        Email email = mapper.toEmail(user);
        RenterAccount renter = renters.findById(id)
                .map(existing -> {
                    existing.syncProfile(name, email);
                    return existing;
                })
                .orElseGet(() -> RenterAccount.open(id, name, email));
        return mapper.toResponse(renters.save(renter));
    }

    @Override
    @Transactional(readOnly = true)
    public RenterAccountResponse getMine(UUID me) {
        return getRenter(me);
    }

    @Override
    public RenterAccountResponse submitDriverLicense(UUID me, SubmitDriverLicenseRequest request) {
        return change(me, renter -> renter.submitDriverLicense(request.number(), request.issuedOn(),
                request.expiresOn(), today()));
    }

    @Override
    public RenterAccountResponse closeMine(UUID me) {
        return change(me, RenterAccount::close);
    }

    @Override
    @Transactional(readOnly = true)
    public RenterAccountResponse getRenter(UUID renterId) {
        return mapper.toResponse(load(renterId));
    }

    @Override
    public RenterAccountResponse verifyDriverLicense(UUID renterId) {
        return change(renterId, renter -> renter.verifyDriverLicense(today()));
    }

    @Override
    public RenterAccountResponse suspend(UUID renterId) {
        return change(renterId, RenterAccount::suspend);
    }

    private RenterAccountResponse change(UUID renterId, Consumer<RenterAccount> change) {
        RenterAccount renter = load(renterId);
        change.accept(renter);
        return mapper.toResponse(renters.save(renter));
    }

    private RenterAccount load(UUID renterId) {
        RenterId id = mapper.toRenterId(renterId);
        return renters.findById(id).orElseThrow(() -> new RenterAccountNotFoundException(id));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
