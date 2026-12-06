package com.carsharing.accounts.infrastructure.persistence.mapper;

import com.carsharing.accounts.domain.model.DriverLicense;
import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.PersonName;
import com.carsharing.accounts.domain.model.RenterAccount;
import com.carsharing.accounts.domain.model.RenterId;
import com.carsharing.accounts.infrastructure.persistence.entity.RenterAccountJpaEntity;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = SharedMappingConfig.class)
public interface RenterAccountPersistenceMapper {

    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    @Mapping(target = "licenseNumber", source = "driverLicense.number")
    @Mapping(target = "licenseIssuedOn", source = "driverLicense.issuedOn")
    @Mapping(target = "licenseExpiresOn", source = "driverLicense.expiresOn")
    @Mapping(target = "licenseVerified", source = "driverLicense.verified")
    RenterAccountJpaEntity toEntity(RenterAccount account);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "firstName", source = "name.firstName")
    @Mapping(target = "lastName", source = "name.lastName")
    @Mapping(target = "email", source = "email.value")
    @Mapping(target = "licenseNumber", source = "driverLicense.number")
    @Mapping(target = "licenseIssuedOn", source = "driverLicense.issuedOn")
    @Mapping(target = "licenseExpiresOn", source = "driverLicense.expiresOn")
    @Mapping(target = "licenseVerified", source = "driverLicense.verified")
    void updateEntity(RenterAccount account, @MappingTarget RenterAccountJpaEntity entity);

    PersonName toPersonName(RenterAccountJpaEntity entity);

    @Mapping(target = "number", source = "licenseNumber")
    @Mapping(target = "issuedOn", source = "licenseIssuedOn")
    @Mapping(target = "expiresOn", source = "licenseExpiresOn")
    @Mapping(target = "verified", source = "licenseVerified")
    DriverLicense toDriverLicense(RenterAccountJpaEntity entity);

    /**
     * Rebuilds the aggregate through its factory method so its invariants hold.
     */
    default RenterAccount toDomain(RenterAccountJpaEntity entity) {
        DriverLicense license = entity.getLicenseNumber() == null ? null : toDriverLicense(entity);
        return RenterAccount.rehydrate(new RenterId(entity.getId()), toPersonName(entity),
                new Email(entity.getEmail()), license, entity.getStatus());
    }

    default UUID toUuid(RenterId id) {
        return id.value();
    }
}
