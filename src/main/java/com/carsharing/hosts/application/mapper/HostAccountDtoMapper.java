package com.carsharing.hosts.application.mapper;

import com.carsharing.hosts.application.dto.ChangePayoutAccountRequest;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.application.dto.HostDriverLicenseResponse;
import com.carsharing.hosts.application.dto.ProfilePhotoResponse;
import com.carsharing.hosts.application.dto.SubmitDriverLicenseRequest;
import com.carsharing.hosts.domain.model.ContractorAgreement;
import com.carsharing.hosts.domain.model.DriverLicense;
import com.carsharing.hosts.domain.model.HostAccount;
import com.carsharing.hosts.domain.model.HostId;
import com.carsharing.hosts.domain.model.ImageId;
import com.carsharing.hosts.domain.model.PayoutAccount;
import com.carsharing.hosts.domain.model.ProfilePhoto;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.shared.domain.PhoneNumber;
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

    PayoutAccount toPayoutAccount(ChangePayoutAccountRequest request);

    DriverLicense toDriverLicense(SubmitDriverLicenseRequest request);

    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    @Mapping(target = "phoneNumber", source = "phoneNumber.value")
    @Mapping(target = "missingForActivation", expression = "java(account.missingForActivation().stream()"
            + ".map(Enum::name).collect(java.util.stream.Collectors.toSet()))")
    @Mapping(target = "requiredAgreementVersion", expression = "java(ContractorAgreement.CURRENT_VERSION)")
    HostAccountResponse toResponse(HostAccount account);

    @Mapping(target = "imageId", source = "imageId.value")
    @Mapping(target = "thumbnailUrl", source = "urls.thumbnailUrl")
    @Mapping(target = "smallUrl", source = "urls.smallUrl")
    @Mapping(target = "mediumUrl", source = "urls.mediumUrl")
    @Mapping(target = "largeUrl", source = "urls.largeUrl")
    ProfilePhotoResponse toResponse(ProfilePhoto photo);

    @Mapping(target = "numberLastDigits", expression = "java(license.lastDigits())")
    HostDriverLicenseResponse toResponse(DriverLicense license);

    default PhoneNumber toPhoneNumber(String phoneNumber) {
        return new PhoneNumber(phoneNumber);
    }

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
