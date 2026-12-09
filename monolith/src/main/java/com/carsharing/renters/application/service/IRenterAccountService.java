package com.carsharing.renters.application.service;

import com.carsharing.renters.application.dto.RenterAccountResponse;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.renters.application.dto.ChangeEmailPreferencesRequest;
import com.carsharing.renters.application.dto.ChangeNameRequest;
import com.carsharing.renters.application.dto.ChangePasswordRequest;
import com.carsharing.renters.application.dto.ConfirmEmailChangeRequest;
import com.carsharing.renters.application.dto.RequestEmailChangeRequest;
import com.carsharing.renters.application.dto.ReinstateAccountRequest;
import com.carsharing.renters.application.dto.RenterSearchResponse;
import com.carsharing.renters.application.dto.RestrictAccountRequest;
import com.carsharing.renters.domain.enums.RenterStatus;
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

    /** The renter chooses which optional emails they get. */
    RenterAccountResponse changeEmailPreferences(UUID me, ChangeEmailPreferencesRequest request);

    /** The renter changes their name, in Keycloak (the login) and in the account. */
    RenterAccountResponse changeName(UUID me, ChangeNameRequest request);

    /**
     * The renter asks to change their email: checks the current password (wrong guesses are limited), refuses the
     * current email and one another login of the realm uses, and records the pending change. The new address gets a
     * confirmation link, the current one a notice. Replaces an earlier pending change.
     */
    RenterAccountResponse requestEmailChange(UUID me, RequestEmailChangeRequest request);

    /** Confirms the pending email change with the token from the link: the login and the account switch to it. */
    RenterAccountResponse confirmEmailChange(UUID me, ConfirmEmailChangeRequest request);

    /** Drops the pending email change; its link stops working. */
    RenterAccountResponse cancelEmailChange(UUID me);

    /**
     * Changes the password after checking the current one (wrong guesses are limited) and signs out every other
     * session of the renter; the session of this request stays logged in.
     */
    void changePassword(AuthenticatedUser user, ChangePasswordRequest request);

    RenterAccountResponse closeMine(UUID me);

    /** Staff only (enforced by Spring Security on {@code /api/v1/admin/**}). */
    RenterAccountResponse getRenter(UUID renterId);

    /** Staff only: renters by part of the name or email, or by id (support v6). */
    RenterSearchResponse search(String query, RenterStatus status, int page, int size);

    /** Staff only: suspend with a statement of reasons (support v6). */
    RenterAccountResponse suspend(UUID renterId, UUID staffId, RestrictAccountRequest request);

    /** Supervisors only (Spring Security): terminate with a statement of reasons (support v6). */
    RenterAccountResponse terminate(UUID renterId, UUID staffId, RestrictAccountRequest request);

    /** Staff only: lift a suspension or termination (support v6). */
    RenterAccountResponse reinstate(UUID renterId, UUID staffId, ReinstateAccountRequest request);
}
