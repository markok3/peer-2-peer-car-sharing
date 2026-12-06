package com.carsharing.hosts.application.service.impl;

import com.carsharing.hosts.application.dto.AcceptAgreementRequest;
import com.carsharing.hosts.HostPhoneVerifier;
import com.carsharing.hosts.application.config.HostsProperties;
import com.carsharing.hosts.application.dto.ChangePayoutAccountRequest;
import com.carsharing.hosts.application.dto.ChangeProfilePhotoRequest;
import com.carsharing.hosts.application.dto.RequestPhoneCodeRequest;
import com.carsharing.hosts.application.dto.SubmitDriverLicenseRequest;
import com.carsharing.hosts.application.dto.VerifyPhoneNumberRequest;
import com.carsharing.hosts.domain.model.UploadedImage;
import com.carsharing.hosts.domain.model.ImageId;
import com.carsharing.hosts.domain.model.ImageUrls;
import com.carsharing.hosts.domain.repository.UploadedImageRepository;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.PhoneNumber;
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
import java.util.Objects;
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
    private final UploadedImageRepository images;
    private final HostPhoneVerifier phoneVerifier;
    private final HostsProperties properties;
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
        if (!properties.phoneVerificationRequired()) {
            return change(me, host -> host.changePhoneNumber(number));
        }
        boolean codeAccepted = Objects.nonNull(request.code()) && phoneVerifier.checkCode(number, request.code());
        return change(me, host -> host.confirmPhoneNumber(number, codeAccepted));
    }

    @Override
    public HostAccountResponse submitDriverLicense(UUID me, SubmitDriverLicenseRequest request) {
        return change(me, host -> host.submitDriverLicense(mapper.toDriverLicense(request), LocalDate.now(clock)));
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
