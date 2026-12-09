package com.carsharing.shared.infrastructure.security.keycloak;

import com.carsharing.shared.security.enums.AccountKind;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.security.keycloak.*}: how this API changes logins in Keycloak (Admin REST API) and checks passwords.
 * In every realm whose logins can be changed (renters, hosts) a confidential client with a service account
 * ({@code client-id}, by default {@code carsharing-api-admin}) holds the realm-management roles {@code manage-users},
 * {@code view-users} and {@code query-users}, and allows the password grant (used only to check a current password).
 *
 * @param baseUrl       where this API reaches Keycloak directly, e.g. http://localhost:8180/auth
 * @param clientId      the admin client, the same in every realm
 * @param clientSecrets the client's secret per realm name ({@code renters}, {@code hosts})
 * @param timeout       connect and read timeout of each call
 */
@ConfigurationProperties("app.security.keycloak")
public record KeycloakAdminProperties(String baseUrl, String clientId, Map<String, String> clientSecrets,
                                      Duration timeout) {

    public KeycloakAdminProperties {
        clientSecrets = Objects.requireNonNullElse(clientSecrets, Map.of());
        timeout = Objects.requireNonNullElse(timeout, Duration.ofSeconds(10));
    }

    /** The admin client's secret in the realm of this kind; empty when the realm has no admin client. */
    public Optional<String> secretOf(AccountKind kind) {
        return Optional.ofNullable(clientSecrets.get(kind.realm())).filter(secret -> !secret.isBlank());
    }
}
