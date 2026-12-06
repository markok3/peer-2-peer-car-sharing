package com.carsharing.accounts.application.service;

import com.carsharing.accounts.application.dto.RegisterAccountRequest;
import com.carsharing.accounts.application.dto.RenameAccountRequest;
import com.carsharing.accounts.application.dto.RenterAccountResponse;
import com.carsharing.accounts.application.dto.SubmitDriverLicenseRequest;
import java.util.UUID;

/**
 * Use cases of renter accounts: registration, driver's license, deactivation.
 */
public interface IRenterAccountService {

    RenterAccountResponse register(RegisterAccountRequest request);

    RenterAccountResponse getRenter(UUID renterId);

    RenterAccountResponse rename(UUID actor, UUID renterId, RenameAccountRequest request);

    RenterAccountResponse submitDriverLicense(UUID actor, UUID renterId, SubmitDriverLicenseRequest request);

    /**
     * Back-office step. Until roles exist, any caller may verify a license.
     */
    RenterAccountResponse verifyDriverLicense(UUID renterId);

    RenterAccountResponse deactivate(UUID actor, UUID renterId);
}
