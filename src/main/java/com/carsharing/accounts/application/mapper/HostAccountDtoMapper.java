package com.carsharing.accounts.application.mapper;

import com.carsharing.accounts.application.dto.HostAccountResponse;
import com.carsharing.accounts.application.dto.RegisterAccountRequest;
import com.carsharing.accounts.application.dto.RenameAccountRequest;
import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.HostAccount;
import com.carsharing.accounts.domain.model.HostId;
import com.carsharing.accounts.domain.model.PersonName;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface HostAccountDtoMapper {

    PersonName toPersonName(RegisterAccountRequest request);

    PersonName toPersonName(RenameAccountRequest request);

    @Mapping(target = "value", source = "email")
    Email toEmail(RegisterAccountRequest request);

    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    HostAccountResponse toResponse(HostAccount account);

    default UUID toUuid(HostId id) {
        return id.value();
    }

    default HostId toHostId(UUID id) {
        return new HostId(id);
    }
}
