package com.carsharing.renters.application.service;

import com.carsharing.renters.application.dto.RenterAccountResponse;
import com.carsharing.renters.application.dto.SubmitDriverLicenseRequest;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.UUID;

/**
 * Use cases of renter accounts. The renter's own use cases take the logged-in account's id ({@code me});
 * there is no "is this my account?" check, because a renter can only ever address their own account.
 */
public interface IRenterAccountService {

    /**
     * Called on every login: opens the account on the first one, afterwards copies name and email from Keycloak.
     * Idempotent.
     */
    RenterAccountResponse linkLogin(AuthenticatedUser user);

    RenterAccountResponse getMine(UUID me);

    RenterAccountResponse submitDriverLicense(UUID me, SubmitDriverLicenseRequest request);

    RenterAccountResponse closeMine(UUID me);

    /** Staff only (enforced by Spring Security on {@code /api/v1/admin/**}). */
    RenterAccountResponse getRenter(UUID renterId);

    /** Staff only. */
    RenterAccountResponse verifyDriverLicense(UUID renterId);

    /** Staff only. */
    RenterAccountResponse suspend(UUID renterId);
}
