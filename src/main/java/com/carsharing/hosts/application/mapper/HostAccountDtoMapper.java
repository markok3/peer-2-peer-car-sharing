package com.carsharing.hosts.application.mapper;

import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.application.dto.ProfilePhotoResponse;
import com.carsharing.hosts.application.dto.AccountRestrictionResponse;
import com.carsharing.hosts.application.dto.HostSummaryResponse;
import com.carsharing.hosts.domain.model.AccountRestriction;
import com.carsharing.hosts.domain.model.ContractorAgreement;
import com.carsharing.hosts.domain.model.HostAccount;
import com.carsharing.hosts.domain.model.HostId;
import com.carsharing.hosts.domain.model.ImageId;
import com.carsharing.hosts.domain.model.ProfilePhoto;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.shared.domain.PhoneNumber;
import com.carsharing.hosts.application.dto.ChangeEmailPreferencesRequest;
import com.carsharing.hosts.application.dto.ChangeSmsPreferencesRequest;
import com.carsharing.hosts.domain.model.SmsPreferences;
import com.carsharing.hosts.application.dto.ChangeNameRequest;
import com.carsharing.hosts.domain.model.EmailPreferences;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class, imports = ContractorAgreement.class)
public interface HostAccountDtoMapper {

    /** Name from the access token ({@code given_name}, {@code family_name}). */
    PersonName toPersonName(AuthenticatedUser user);

    /** Email from the access token. */
    @Mapping(target = "value", source = "email")
    Email toEmail(AuthenticatedUser user);

    /** Name from the Settings form. */
    PersonName toPersonName(ChangeNameRequest request);

    default Email toEmail(String email) {
        return new Email(email);
    }

    @Mapping(target = "firstName", source = "account.name.firstName")
    @Mapping(target = "lastName", source = "account.name.lastName")
    @Mapping(target = "email", source = "account.email.value")
    @Mapping(target = "pendingEmail", source = "account.pendingEmailChange.newEmail")
    @Mapping(target = "pendingEmailExpiresAt", source = "account.pendingEmailChange.expiresAt")
    @Mapping(target = "phoneNumber", source = "account.phoneNumber.value")
    @Mapping(target = "missingForActivation", expression = "java(account.missingForActivation(payoutAccountReady).stream()"
            + ".map(Enum::name).collect(java.util.stream.Collectors.toSet()))")
    @Mapping(target = "requiredAgreementVersion", expression = "java(ContractorAgreement.CURRENT_VERSION)")
    HostAccountResponse toResponse(HostAccount account, boolean payoutAccountReady);

    AccountRestrictionResponse toResponse(AccountRestriction restriction);

    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    HostSummaryResponse toSummary(HostAccount account);

    @Mapping(target = "imageId", source = "imageId.value")
    @Mapping(target = "thumbnailUrl", source = "urls.thumbnailUrl")
    @Mapping(target = "smallUrl", source = "urls.smallUrl")
    @Mapping(target = "mediumUrl", source = "urls.mediumUrl")
    @Mapping(target = "largeUrl", source = "urls.largeUrl")
    ProfilePhotoResponse toResponse(ProfilePhoto photo);

    default PhoneNumber toPhoneNumber(String phoneNumber) {
        return new PhoneNumber(phoneNumber);
    }

    EmailPreferences toEmailPreferences(ChangeEmailPreferencesRequest request);

    SmsPreferences toSmsPreferences(ChangeSmsPreferencesRequest request);

    default UUID toUuid(HostId id) {
        return id.value();
    }

    default HostId toHostId(UUID id) {
        return new HostId(id);
    }

    default ImageId toImageId(UUID id) {
        return new ImageId(id);
    }
}
