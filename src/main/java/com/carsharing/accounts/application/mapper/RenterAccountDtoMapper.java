package com.carsharing.accounts.application.mapper;

import com.carsharing.accounts.application.dto.RenterAccountResponse;
import com.carsharing.accounts.application.dto.RegisterAccountRequest;
import com.carsharing.accounts.application.dto.RenameAccountRequest;
import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.RenterAccount;
import com.carsharing.accounts.domain.model.RenterId;
import com.carsharing.accounts.domain.model.PersonName;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface RenterAccountDtoMapper {

    PersonName toPersonName(RegisterAccountRequest request);

    PersonName toPersonName(RenameAccountRequest request);

    @Mapping(target = "value", source = "email")
    Email toEmail(RegisterAccountRequest request);

    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    RenterAccountResponse toResponse(RenterAccount account);

    default UUID toUuid(RenterId id) {
        return id.value();
    }

    default RenterId toRenterId(UUID id) {
        return new RenterId(id);
    }
}
