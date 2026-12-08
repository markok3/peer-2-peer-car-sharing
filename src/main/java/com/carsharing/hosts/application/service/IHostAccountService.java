package com.carsharing.hosts.application.service;

import com.carsharing.hosts.application.dto.AcceptAgreementRequest;
import com.carsharing.hosts.application.dto.ChangeProfilePhotoRequest;
import com.carsharing.hosts.application.dto.RequestPhoneCodeRequest;
import com.carsharing.hosts.application.dto.VerifyPhoneNumberRequest;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.domain.model.HostId;
import com.carsharing.hosts.domain.model.ImageId;
import com.carsharing.hosts.domain.model.ImageUrls;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.hosts.application.dto.ChangeEmailPreferencesRequest;
import com.carsharing.hosts.application.dto.ChangeSmsPreferencesRequest;
import com.carsharing.hosts.application.dto.ChangeNameRequest;
import com.carsharing.hosts.application.dto.ChangePasswordRequest;
import com.carsharing.hosts.application.dto.ConfirmEmailChangeRequest;
import com.carsharing.hosts.application.dto.RequestEmailChangeRequest;
import java.util.List;
import com.carsharing.hosts.application.dto.HostSearchResponse;
import com.carsharing.hosts.application.dto.ReinstateAccountRequest;
import com.carsharing.hosts.application.dto.RestrictAccountRequest;
import com.carsharing.hosts.domain.enums.HostStatus;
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

    /** Accounts that never published their public profile (opened before {@code HostPublicProfileChanged}). */
    List<UUID> hostsWithUnsharedPublicProfile();

    /** Publishes the host's public profile once if it never was. Idempotent; own transaction per host. */
    void shareUnsharedPublicProfile(UUID hostId);

    /** Step "Profile photo": a ready image the host uploaded through Media. */
    HostAccountResponse changeProfilePhoto(UUID me, ChangeProfilePhotoRequest request);

    /** Step "Mobile number": sends a one-time code by SMS. */
    void requestPhoneCode(UUID me, RequestPhoneCodeRequest request);

    /** Step "Mobile number": keeps the number when the code sent to it is right. */
    HostAccountResponse verifyPhoneNumber(UUID me, VerifyPhoneNumberRequest request);

    HostAccountResponse acceptAgreement(UUID me, AcceptAgreementRequest request);

    HostAccountResponse activate(UUID me);

    /** The host chooses which optional emails they get. */
    HostAccountResponse changeEmailPreferences(UUID me, ChangeEmailPreferencesRequest request);

    /** The host chooses which optional text messages they get on their verified mobile number. */
    HostAccountResponse changeSmsPreferences(UUID me, ChangeSmsPreferencesRequest request);

    /** The host changes their name, in Keycloak (the login) and in the account. */
    HostAccountResponse changeName(UUID me, ChangeNameRequest request);

    /**
     * The host asks to change their email: checks the current password (wrong guesses are limited), refuses the
     * current email and one another login of the realm uses, and records the pending change. The new address gets a
     * confirmation link, the current one a notice. Replaces an earlier pending change.
     */
    HostAccountResponse requestEmailChange(UUID me, RequestEmailChangeRequest request);

    /** Confirms the pending email change with the token from the link: the login and the account switch to it. */
    HostAccountResponse confirmEmailChange(UUID me, ConfirmEmailChangeRequest request);

    /** Drops the pending email change; its link stops working. */
    HostAccountResponse cancelEmailChange(UUID me);

    /**
     * Changes the password after checking the current one (wrong guesses are limited) and signs out every other
     * session of the host; the session of this request stays logged in.
     */
    void changePassword(AuthenticatedUser user, ChangePasswordRequest request);

    HostAccountResponse closeMine(UUID me);

    /**
     * Media processed (or reprocessed) a public image a host uploaded (event listener): Hosts keeps its URLs and
     * refreshes the profile photo showing it. Idempotent.
     */
    void imageProcessed(ImageId imageId, HostId uploadedBy, int specVersion, ImageUrls urls);

    /** Staff only (enforced by Spring Security on {@code /api/v1/admin/**}). */
    HostAccountResponse getHost(UUID hostId);


    /** Staff only: hosts by part of the name or email, or by id (support v6). */
    HostSearchResponse search(String query, HostStatus status, int page, int size);

    /** Staff only: suspend with a statement of reasons (support v6). */
    HostAccountResponse suspend(UUID hostId, UUID staffId, RestrictAccountRequest request);

    /** Supervisors only (Spring Security): terminate with a statement of reasons (support v6). */
    HostAccountResponse terminate(UUID hostId, UUID staffId, RestrictAccountRequest request);

    /** Staff only: lift a suspension or termination (support v6). */
    HostAccountResponse reinstate(UUID hostId, UUID staffId, ReinstateAccountRequest request);
}
