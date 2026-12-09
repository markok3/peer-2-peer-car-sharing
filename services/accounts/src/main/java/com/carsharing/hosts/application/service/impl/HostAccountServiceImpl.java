package com.carsharing.hosts.application.service.impl;

import com.carsharing.hosts.application.dto.AcceptAgreementRequest;
import com.carsharing.hosts.application.dto.ChangeProfilePhotoRequest;
import com.carsharing.hosts.application.dto.RequestPhoneCodeRequest;
import com.carsharing.hosts.application.dto.VerifyPhoneNumberRequest;
import com.carsharing.hosts.domain.model.UploadedImage;
import com.carsharing.hosts.domain.model.ImageId;
import com.carsharing.hosts.domain.model.ImageUrls;
import com.carsharing.hosts.domain.repository.UploadedImageRepository;
import com.carsharing.shared.domain.ServiceUnavailableException;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.PhoneNumber;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.PayoutReadiness;
import com.carsharing.hosts.application.port.IPhoneVerification;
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
import com.carsharing.hosts.application.dto.ChangeEmailPreferencesRequest;
import com.carsharing.hosts.application.dto.ChangeSmsPreferencesRequest;
import com.carsharing.hosts.application.dto.ChangeNameRequest;
import com.carsharing.hosts.application.dto.ChangePasswordRequest;
import com.carsharing.hosts.application.dto.ConfirmEmailChangeRequest;
import com.carsharing.hosts.application.dto.RequestEmailChangeRequest;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.security.ICurrentPasswordCheck;
import com.carsharing.shared.security.ILoginAccounts;
import com.carsharing.shared.security.LoginAccountsUnavailableException;
import com.carsharing.shared.security.enums.AccountKind;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import com.carsharing.hosts.application.dto.HostSearchResponse;
import com.carsharing.hosts.application.dto.ReinstateAccountRequest;
import com.carsharing.hosts.application.dto.RestrictAccountRequest;
import com.carsharing.hosts.domain.enums.HostStatus;
import com.carsharing.hosts.domain.repository.HostAccountSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Host account use cases. Maps requests to domain values and aggregates to responses (MapStruct);
 * the rules live in {@link HostAccount}.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class HostAccountServiceImpl implements IHostAccountService {

    private static final AccountKind KIND = AccountKind.HOST;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_SEARCH_PAGE = 50;

    private final HostAccountRepository hosts;
    private final PayoutReadiness payoutReadiness;
    private final UploadedImageRepository images;
    private final IPhoneVerification phoneVerifier;
    private final HostAccountDtoMapper mapper;
    private final Clock clock;
    private final ILoginAccounts loginAccounts;
    private final ICurrentPasswordCheck currentPassword;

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
        return respond(hosts.save(host));
    }

    @Override
    @Transactional(readOnly = true)
    public HostAccountResponse getMine(UUID me) {
        return getHost(me);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> hostsWithUnsharedPublicProfile() {
        return hosts.findByPublicProfileSharedAtIsNull().stream().map(host -> host.getId().value()).toList();
    }

    @Override
    public void shareUnsharedPublicProfile(UUID hostId) {
        hosts.findById(mapper.toHostId(hostId)).ifPresent(host -> {
            host.shareUnsharedPublicProfile();
            hosts.save(host);
        });
    }

    @Override
    public HostAccountResponse changeProfilePhoto(UUID me, ChangeProfilePhotoRequest request) {
        ImageId imageId = mapper.toImageId(request.imageId());
        UploadedImage image = images.findById(imageId).orElseThrow(() -> new BusinessRuleViolationException(
                "Image %s is still processing, is not public or does not exist; try again in a moment"
                        .formatted(imageId)));
        return change(me, host -> host.changeProfilePhoto(image));
    }

    @Override
    @Transactional(readOnly = true)
    public void requestPhoneCode(UUID me, RequestPhoneCodeRequest request) {
        PhoneNumber number = load(me).startPhoneVerification(mapper.toPhoneNumber(request.phoneNumber()));
        phoneVerifier.sendCode(number);
    }

    @Override
    public HostAccountResponse verifyPhoneNumber(UUID me, VerifyPhoneNumberRequest request) {
        PhoneNumber number = mapper.toPhoneNumber(request.phoneNumber());
        boolean codeAccepted = phoneVerifier.checkCode(number, request.code());
        return change(me, host -> host.confirmPhoneNumber(number, codeAccepted));
    }

    @Override
    public void imageProcessed(ImageId imageId, HostId uploadedBy, int specVersion, ImageUrls urls) {
        UploadedImage image = images.findById(imageId)
                .map(known -> {
                    known.reprocessed(specVersion, urls);
                    return known;
                })
                .orElseGet(() -> UploadedImage.processed(imageId, uploadedBy, specVersion, urls));
        images.save(image);
        hosts.findById(uploadedBy).ifPresent(host -> {
            host.imageReprocessed(image);
            hosts.save(host);
        });
    }

    @Override
    public HostAccountResponse acceptAgreement(UUID me, AcceptAgreementRequest request) {
        return change(me, host -> host.acceptAgreement(request.version(), LocalDate.now(clock)));
    }

    @Override
    public HostAccountResponse activate(UUID me) {
        return change(me, host -> host.activate(payoutReadiness.isReady(me)));
    }

    @Override
    public HostAccountResponse changeEmailPreferences(UUID me, ChangeEmailPreferencesRequest request) {
        return change(me, account -> account.changeEmailPreferences(mapper.toEmailPreferences(request)));
    }

    @Override
    public HostAccountResponse changeSmsPreferences(UUID me, ChangeSmsPreferencesRequest request) {
        return change(me, account -> account.changeSmsPreferences(mapper.toSmsPreferences(request)));
    }

    /** Keycloak is changed after the aggregate accepted the change, so a refused change never reaches Keycloak. */
    @Override
    public HostAccountResponse changeName(UUID me, ChangeNameRequest request) {
        HostAccount host = load(me);
        host.changeName(mapper.toPersonName(request));
        loginAccounts.changeName(KIND, me, host.getName());
        return respond(hosts.save(host));
    }

    @Override
    public HostAccountResponse requestEmailChange(UUID me, RequestEmailChangeRequest request) {
        HostAccount host = load(me);
        currentPassword.confirm(KIND, me, host.getEmail(), request.currentPassword());
        Email newEmail = mapper.toEmail(request.newEmail());
        host.requestEmailChange(newEmail, newConfirmationToken(), clock.instant());
        if (loginAccounts.isEmailTaken(KIND, newEmail)) {
            throw new FieldRuleViolationException("newEmail", "Another account already uses this email");
        }
        return respond(hosts.save(host));
    }

    @Override
    public HostAccountResponse confirmEmailChange(UUID me, ConfirmEmailChangeRequest request) {
        HostAccount host = load(me);
        host.confirmEmailChange(request.token(), clock.instant());
        loginAccounts.changeEmail(KIND, me, host.getEmail());
        return respond(hosts.save(host));
    }

    @Override
    public HostAccountResponse cancelEmailChange(UUID me) {
        return change(me, HostAccount::cancelEmailChange);
    }

    /**
     * The password is changed before the other sessions are ended: if ending them fails, the new password still
     * holds (and the host is told), and the failure is logged.
     */
    @Override
    public void changePassword(AuthenticatedUser user, ChangePasswordRequest request) {
        HostAccount host = load(user.id());
        currentPassword.confirm(KIND, user.id(), host.getEmail(), request.currentPassword());
        host.passwordChanged();
        loginAccounts.changePassword(KIND, user.id(), request.newPassword());
        try {
            loginAccounts.signOutOtherSessions(KIND, user.id(), user.sessionId());
        } catch (LoginAccountsUnavailableException ex) {
            log.error("Password of {} {} changed, but its other sessions could not be signed out", KIND,
                    user.id(), ex);
        }
        hosts.save(host);
    }

    @Override
    public HostAccountResponse closeMine(UUID me) {
        return change(me, HostAccount::close);
    }

    @Override
    @Transactional(readOnly = true)
    public HostAccountResponse getHost(UUID hostId) {
        return respond(load(hostId));
    }

    @Override
    @Transactional(readOnly = true)
    public HostSearchResponse search(String query, HostStatus status, int page, int size) {
        Page<HostAccount> found = hosts.findAll(
                Specification.allOf(HostAccountSpecifications.matching(query),
                        HostAccountSpecifications.withStatus(status)),
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_SEARCH_PAGE),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return new HostSearchResponse(found.map(mapper::toSummary).getContent(), found.getNumber(),
                found.getSize(), found.getTotalElements(), found.getTotalPages());
    }

    @Override
    public HostAccountResponse suspend(UUID hostId, UUID staffId, RestrictAccountRequest request) {
        return change(hostId, host -> host.suspend(request.reason(), request.statement(), staffId,
                clock.instant()));
    }

    @Override
    public HostAccountResponse terminate(UUID hostId, UUID staffId, RestrictAccountRequest request) {
        return change(hostId, host -> host.terminate(request.reason(), request.statement(), staffId,
                clock.instant()));
    }

    @Override
    public HostAccountResponse reinstate(UUID hostId, UUID staffId, ReinstateAccountRequest request) {
        return change(hostId, host -> host.reinstate(staffId, request.note()));
    }

    /** 32 random bytes, URL-safe: the token in the confirmation link. */
    private static String newConfirmationToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private HostAccountResponse change(UUID hostId, Consumer<HostAccount> change) {
        HostAccount host = load(hostId);
        change.accept(host);
        return respond(hosts.save(host));
    }

    /**
     * The response, with what is still missing. Only an onboarding host needs Balances' answer on the payout account;
     * reading an active host's own account never waits on Balances (context map decisions v1). When Balances does not
     * answer (a separate service since migration step 10) the payout account is shown as not ready yet, so opening the
     * account, reading it and the other onboarding steps still work; only {@link #activate} needs the real answer.
     */
    private HostAccountResponse respond(HostAccount host) {
        return mapper.toResponse(host, !host.isOnboarding() || payoutAccountReadyAsFarAsKnown(host));
    }

    private boolean payoutAccountReadyAsFarAsKnown(HostAccount host) {
        try {
            return payoutReadiness.isReady(host.getId().value());
        } catch (ServiceUnavailableException e) {
            log.warn("Showing host {}'s payout account as not ready: {}", host.getId().value(), e.getMessage());
            return false;
        }
    }

    private HostAccount load(UUID hostId) {
        HostId id = mapper.toHostId(hostId);
        return hosts.findById(id).orElseThrow(() -> new HostAccountNotFoundException(id));
    }
}
