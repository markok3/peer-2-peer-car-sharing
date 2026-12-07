package com.carsharing.hosts.application.service;

import com.carsharing.hosts.application.dto.AcceptAgreementRequest;
import com.carsharing.hosts.application.dto.ChangePayoutAccountRequest;
import com.carsharing.hosts.application.dto.ChangeProfilePhotoRequest;
import com.carsharing.hosts.application.dto.RequestPhoneCodeRequest;
import com.carsharing.hosts.application.dto.VerifyPhoneNumberRequest;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.domain.model.HostId;
import com.carsharing.hosts.domain.model.ImageId;
import com.carsharing.hosts.domain.model.ImageUrls;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.hosts.application.dto.ChangeEmailPreferencesRequest;
import java.util.UUID;

/**
 * Use cases of host accounts: linking the login, contractor onboarding, suspension and closing.
 * The host's own use cases take the logged-in account's id ({@code me}).
 */
public interface IHostAccountService {

    /**
     * Called on every login: opens the account on the first one, afterwards copies name and email from Keycloak.
     * Idempotent.
     */
    HostAccountResponse linkLogin(AuthenticatedUser user);

    HostAccountResponse getMine(UUID me);

    /** Step "Profile photo": a ready image the host uploaded through Media. */
    HostAccountResponse changeProfilePhoto(UUID me, ChangeProfilePhotoRequest request);

    /** Step "Mobile number": sends a one-time code by SMS. */
    void requestPhoneCode(UUID me, RequestPhoneCodeRequest request);

    /** Step "Mobile number": keeps the number when the code is right. */
    HostAccountResponse verifyPhoneNumber(UUID me, VerifyPhoneNumberRequest request);

    /** Step "Payout" (placeholder: the account is only saved, no payment provider yet). */
    HostAccountResponse changePayoutAccount(UUID me, ChangePayoutAccountRequest request);

    HostAccountResponse acceptAgreement(UUID me, AcceptAgreementRequest request);

    HostAccountResponse activate(UUID me);

    /** The host chooses which optional emails they get. */
    HostAccountResponse changeEmailPreferences(UUID me, ChangeEmailPreferencesRequest request);

    HostAccountResponse closeMine(UUID me);

    /**
     * Media processed (or reprocessed) a public image a host uploaded (event listener): Hosts keeps its URLs and
     * refreshes the profile photo showing it. Idempotent.
     */
    void imageProcessed(ImageId imageId, HostId uploadedBy, int specVersion, ImageUrls urls);

    /** Staff only (enforced by Spring Security on {@code /api/v1/admin/**}). */
    HostAccountResponse getHost(UUID hostId);

    /** Staff only. */
    HostAccountResponse suspend(UUID hostId);
}
