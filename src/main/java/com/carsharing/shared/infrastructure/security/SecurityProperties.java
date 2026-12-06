package com.carsharing.shared.infrastructure.security;

import com.carsharing.shared.security.AccountKind;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.security.*} in {@code application.yml}.
 *
 * @param keycloakUrl        base URL of Keycloak as it appears in the tokens' {@code iss}, e.g. http://localhost:8180
 * @param audience           value every access token must carry in {@code aud}
 * @param corsAllowedOrigins browser origins allowed to call the API (the Next.js frontend)
 */
@ConfigurationProperties("app.security")
public record SecurityProperties(String keycloakUrl, String audience, List<String> corsAllowedOrigins) {

    /** The issuer of tokens from the realm of the given kind, e.g. http://localhost:8180/realms/renters. */
    public String issuerOf(AccountKind kind) {
        return keycloakUrl.replaceAll("/+$", "") + "/realms/" + kind.realm();
    }
}
