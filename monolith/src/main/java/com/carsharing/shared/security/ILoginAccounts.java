package com.carsharing.shared.security;

import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.shared.security.enums.AccountKind;
import java.util.UUID;

/**
 * The logins behind the accounts, kept by the identity provider (Keycloak, one realm per {@link AccountKind}).
 * Renters and Hosts change a login's name, email and password through this port, in their own forms; the identity
 * provider stays the only place credentials are stored. Technical only: the rules (who may change what, pending
 * email changes) live in the account aggregates.
 * <p>
 * Supported for {@link AccountKind#RENTER} and {@link AccountKind#HOST}. Failures of the identity provider are
 * {@link LoginAccountsUnavailableException}s.
 */
public interface ILoginAccounts {

    /** Replaces the login's first and last name. */
    void changeName(AccountKind kind, UUID accountId, PersonName name);

    /** Whether another login of this realm already uses the email (emails are unique per realm, not across them). */
    boolean isEmailTaken(AccountKind kind, Email email);

    /**
     * Replaces the login's email, which is also its username, and marks it verified (the account proved it owns the
     * address before this is called).
     *
     * @throws com.carsharing.shared.domain.FieldRuleViolationException ({@code newEmail}) when another login took
     *         the email in the meantime
     */
    void changeEmail(AccountKind kind, UUID accountId, Email email);

    /** Whether the password is the login's current password. Opens no session that outlives the check. */
    boolean verifyPassword(AccountKind kind, Email email, String password);

    /**
     * Sets a new password (not temporary).
     *
     * @throws com.carsharing.shared.domain.FieldRuleViolationException ({@code newPassword}) when the realm's
     *         password policy refuses it
     */
    void changePassword(AccountKind kind, UUID accountId, String newPassword);

    /**
     * Ends every login session of the account except the given one (the session of the current request, the
     * access token's {@code sid}; {@code null} ends them all).
     */
    void signOutOtherSessions(AccountKind kind, UUID accountId, String currentSessionId);
}
