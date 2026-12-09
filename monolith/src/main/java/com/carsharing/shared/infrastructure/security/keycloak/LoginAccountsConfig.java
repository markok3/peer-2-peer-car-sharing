package com.carsharing.shared.infrastructure.security.keycloak;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Binds {@code app.security.keycloak.*} for {@link KeycloakLoginAccounts}. Until migration step 10 the platform's
 * {@code SecurityConfig} did it for every deployable; only Renters and Hosts change login accounts.
 */
@Configuration
@EnableConfigurationProperties(KeycloakAdminProperties.class)
public class LoginAccountsConfig {
}
