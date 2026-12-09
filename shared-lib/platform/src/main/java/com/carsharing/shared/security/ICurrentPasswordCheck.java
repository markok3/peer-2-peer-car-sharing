package com.carsharing.shared.security;

import com.carsharing.shared.domain.Email;
import com.carsharing.shared.security.enums.AccountKind;
import java.util.UUID;

/**
 * Asks for the current password before a sensitive change of a login (its email or password). Limits wrong
 * guesses per account: after {@value #MAX_WRONG_ATTEMPTS} wrong passwords within {@value #WINDOW_MINUTES} minutes
 * every further try is refused until the window has passed.
 */
public interface ICurrentPasswordCheck {

    int MAX_WRONG_ATTEMPTS = 5;
    int WINDOW_MINUTES = 15;

    /**
     * Passes when the password is the login's current one.
     *
     * @param email the login's current email (its username)
     * @throws com.carsharing.shared.domain.FieldRuleViolationException ({@code currentPassword}, 422) when it is wrong
     * @throws com.carsharing.shared.domain.TooManyAttemptsException (429) after too many wrong passwords
     */
    void confirm(AccountKind kind, UUID accountId, Email email, String password);
}
