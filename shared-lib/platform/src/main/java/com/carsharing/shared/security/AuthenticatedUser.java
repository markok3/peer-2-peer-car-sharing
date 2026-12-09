package com.carsharing.shared.security;

import com.carsharing.shared.security.enums.AccountKind;
import java.util.UUID;

/**
 * The person behind the current request, taken from the Keycloak access token.
 * Controllers receive it as a method parameter (or only its id with {@link CurrentAccount}).
 *
 * @param id        the token's {@code sub}: the Keycloak user id, which is also the account id
 *                  ({@code RenterId} or {@code HostId}) in this application
 * @param kind      which realm issued the token
 * @param email     the {@code email} claim
 * @param firstName the {@code given_name} claim
 * @param lastName  the {@code family_name} claim
 * @param sessionId the {@code sid} claim: the Keycloak login session this token belongs to ({@code null} when the
 *                  token has none). Used to keep this session when the other ones are signed out
 */
public record AuthenticatedUser(UUID id, AccountKind kind, String email, String firstName, String lastName,
                                String sessionId) {

    /**
     * How this user is recorded in {@code created_by}, {@code updated_by} and the change history,
     * for example {@code renter:6f1c...}. The prefix keeps renter and host ids apart.
     */
    public String auditorName() {
        return auditorName(kind, id);
    }

    public static String auditorName(AccountKind kind, UUID id) {
        return kind.name().toLowerCase() + ":" + id;
    }
}
