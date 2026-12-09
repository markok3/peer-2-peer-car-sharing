package com.carsharing.renters.application.mapper;

import com.carsharing.renters.application.dto.AccountRestrictionResponse;
import com.carsharing.renters.application.dto.RenterSummaryResponse;
import com.carsharing.renters.domain.model.AccountRestriction;
import com.carsharing.renters.application.dto.LicenseCheckResponse;
import com.carsharing.renters.application.dto.RenterAccountResponse;
import com.carsharing.renters.domain.model.LicenseCheck;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.renters.domain.model.RenterAccount;
import com.carsharing.renters.domain.model.RenterId;
import com.carsharing.renters.application.dto.ChangeEmailPreferencesRequest;
import com.carsharing.renters.application.dto.ChangeNameRequest;
import com.carsharing.renters.domain.model.EmailPreferences;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface RenterAccountDtoMapper {

    /** Name from the access token ({@code given_name}, {@code family_name}). */
    PersonName toPersonName(AuthenticatedUser user);

    /** Email from the access token. */
    @Mapping(target = "value", source = "email")
    Email toEmail(AuthenticatedUser user);

    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    @Mapping(target = "pendingEmail", source = "pendingEmailChange.newEmail")
    @Mapping(target = "pendingEmailExpiresAt", source = "pendingEmailChange.expiresAt")
    RenterAccountResponse toResponse(RenterAccount account);

    AccountRestrictionResponse toResponse(AccountRestriction restriction);

    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    @Mapping(target = "licenseVerified", expression = "java(java.util.Objects.nonNull(account.getDriverLicense()) && account.getDriverLicense().verified())")
    RenterSummaryResponse toSummary(RenterAccount account);

    /** Name from the Settings form. */
    PersonName toPersonName(ChangeNameRequest request);

    default Email toEmail(String email) {
        return new Email(email);
    }

    LicenseCheckResponse toResponse(LicenseCheck check);

    EmailPreferences toEmailPreferences(ChangeEmailPreferencesRequest request);

    default UUID toUuid(RenterId id) {
        return id.value();
    }

    default RenterId toRenterId(UUID id) {
        return new RenterId(id);
    }
}
