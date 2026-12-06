package com.carsharing.hosts.application.service;

import com.carsharing.hosts.application.dto.AcceptAgreementRequest;
import com.carsharing.hosts.application.dto.ChangePayoutAccountRequest;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.shared.security.AuthenticatedUser;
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

    HostAccountResponse changePayoutAccount(UUID me, ChangePayoutAccountRequest request);

    HostAccountResponse acceptAgreement(UUID me, AcceptAgreementRequest request);

    HostAccountResponse activate(UUID me);

    HostAccountResponse closeMine(UUID me);

    /** Staff only (enforced by Spring Security on {@code /api/v1/admin/**}). */
    HostAccountResponse getHost(UUID hostId);

    /** Staff only. */
    HostAccountResponse suspend(UUID hostId);
}
