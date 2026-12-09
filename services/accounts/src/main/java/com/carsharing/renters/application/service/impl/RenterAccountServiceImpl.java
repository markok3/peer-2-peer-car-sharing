package com.carsharing.renters.application.service.impl;

import com.carsharing.renters.application.dto.RenterAccountResponse;
import com.carsharing.renters.application.mapper.RenterAccountDtoMapper;
import com.carsharing.renters.application.service.IRenterAccountService;
import com.carsharing.renters.domain.exception.RenterAccountNotFoundException;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.renters.domain.enums.RenterStatus;
import com.carsharing.renters.domain.model.RenterAccount;
import com.carsharing.renters.domain.model.RenterId;
import com.carsharing.renters.domain.repository.RenterAccountRepository;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.renters.application.dto.ChangeEmailPreferencesRequest;
import com.carsharing.renters.application.dto.ChangeNameRequest;
import com.carsharing.renters.application.dto.ChangePasswordRequest;
import com.carsharing.renters.application.dto.ConfirmEmailChangeRequest;
import com.carsharing.renters.application.dto.RequestEmailChangeRequest;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.security.ICurrentPasswordCheck;
import com.carsharing.shared.security.ILoginAccounts;
import com.carsharing.shared.security.LoginAccountsUnavailableException;
import com.carsharing.shared.security.enums.AccountKind;
import java.security.SecureRandom;
import java.util.Base64;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Consumer;
import com.carsharing.renters.application.dto.ReinstateAccountRequest;
import com.carsharing.renters.application.dto.RenterSearchResponse;
import com.carsharing.renters.application.dto.RestrictAccountRequest;
import com.carsharing.renters.domain.enums.RenterStatus;
import com.carsharing.renters.domain.repository.RenterAccountSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Renter account use cases. Maps requests to domain values and aggregates to responses (MapStruct);
 * the rules live in {@link RenterAccount}.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class RenterAccountServiceImpl implements IRenterAccountService {

    private static final AccountKind KIND = AccountKind.RENTER;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_SEARCH_PAGE = 50;

    private final RenterAccountRepository renters;
    private final RenterAccountDtoMapper mapper;
    private final LicenseAutoVerification autoVerification;
    private final ILoginAccounts loginAccounts;
    private final ICurrentPasswordCheck currentPassword;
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
        if (renter.getStatus() == RenterStatus.ACTIVE) {
            autoVerification.approveIfEnabled(renter);
        }
        return mapper.toResponse(renters.save(renter));
    }

    @Override
    @Transactional(readOnly = true)
    public RenterAccountResponse getMine(UUID me) {
        return getRenter(me);
    }

    @Override
    public RenterAccountResponse changeEmailPreferences(UUID me, ChangeEmailPreferencesRequest request) {
        return change(me, account -> account.changeEmailPreferences(mapper.toEmailPreferences(request)));
    }

    /** Keycloak is changed after the aggregate accepted the change, so a refused change never reaches Keycloak. */
    @Override
    public RenterAccountResponse changeName(UUID me, ChangeNameRequest request) {
        RenterAccount renter = load(me);
        renter.changeName(mapper.toPersonName(request));
        loginAccounts.changeName(KIND, me, renter.getName());
        return mapper.toResponse(renters.save(renter));
    }

    @Override
    public RenterAccountResponse requestEmailChange(UUID me, RequestEmailChangeRequest request) {
        RenterAccount renter = load(me);
        currentPassword.confirm(KIND, me, renter.getEmail(), request.currentPassword());
        Email newEmail = mapper.toEmail(request.newEmail());
        renter.requestEmailChange(newEmail, newConfirmationToken(), clock.instant());
        if (loginAccounts.isEmailTaken(KIND, newEmail)) {
            throw new FieldRuleViolationException("newEmail", "Another account already uses this email");
        }
        return mapper.toResponse(renters.save(renter));
    }

    @Override
    public RenterAccountResponse confirmEmailChange(UUID me, ConfirmEmailChangeRequest request) {
        RenterAccount renter = load(me);
        renter.confirmEmailChange(request.token(), clock.instant());
        loginAccounts.changeEmail(KIND, me, renter.getEmail());
        return mapper.toResponse(renters.save(renter));
    }

    @Override
    public RenterAccountResponse cancelEmailChange(UUID me) {
        return change(me, RenterAccount::cancelEmailChange);
    }

    /**
     * The password is changed before the other sessions are ended: if ending them fails, the new password still
     * holds (and the renter is told), and the failure is logged.
     */
    @Override
    public void changePassword(AuthenticatedUser user, ChangePasswordRequest request) {
        RenterAccount renter = load(user.id());
        currentPassword.confirm(KIND, user.id(), renter.getEmail(), request.currentPassword());
        renter.passwordChanged();
        loginAccounts.changePassword(KIND, user.id(), request.newPassword());
        try {
            loginAccounts.signOutOtherSessions(KIND, user.id(), user.sessionId());
        } catch (LoginAccountsUnavailableException ex) {
            log.error("Password of {} {} changed, but its other sessions could not be signed out", KIND,
                    user.id(), ex);
        }
        renters.save(renter);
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
    @Transactional(readOnly = true)
    public RenterSearchResponse search(String query, RenterStatus status, int page, int size) {
        Page<RenterAccount> found = renters.findAll(
                Specification.allOf(RenterAccountSpecifications.matching(query),
                        RenterAccountSpecifications.withStatus(status)),
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_SEARCH_PAGE),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return new RenterSearchResponse(found.map(mapper::toSummary).getContent(), found.getNumber(),
                found.getSize(), found.getTotalElements(), found.getTotalPages());
    }

    @Override
    public RenterAccountResponse suspend(UUID renterId, UUID staffId, RestrictAccountRequest request) {
        return change(renterId, renter -> renter.suspend(request.reason(), request.statement(), staffId,
                clock.instant()));
    }

    @Override
    public RenterAccountResponse terminate(UUID renterId, UUID staffId, RestrictAccountRequest request) {
        return change(renterId, renter -> renter.terminate(request.reason(), request.statement(), staffId,
                clock.instant()));
    }

    @Override
    public RenterAccountResponse reinstate(UUID renterId, UUID staffId, ReinstateAccountRequest request) {
        return change(renterId, renter -> renter.reinstate(staffId, request.note()));
    }

    /** 32 random bytes, URL-safe: the token in the confirmation link. */
    private static String newConfirmationToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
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
}
