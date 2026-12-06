package com.carsharing.shared.infrastructure.security;

import com.carsharing.shared.security.enums.AccountKind;
import java.util.List;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.security.*} in {@code application.yml}.
 *
 * @param keycloakUrl         Keycloak's public URL, as it appears in the tokens' {@code iss}. The browser reaches
 *                            Keycloak under the frontend's origin, so locally http://localhost:3000/auth
 * @param keycloakInternalUrl where this API reaches Keycloak directly to fetch the signing keys, e.g.
 *                            http://localhost:8180/auth. Defaults to {@code keycloakUrl}
 * @param audience           value every access token must carry in {@code aud}
 * @param corsAllowedOrigins browser origins allowed to call the API (the Next.js frontend)
 */
@ConfigurationProperties("app.security")
public record SecurityProperties(String keycloakUrl, String keycloakInternalUrl, String audience,
                                 List<String> corsAllowedOrigins) {

    /** The issuer of tokens from the realm of the given kind, e.g. http://localhost:3000/auth/realms/renters. */
    public String issuerOf(AccountKind kind) {
        return trim(keycloakUrl) + "/realms/" + kind.realm();
    }

    /** The realm's signing keys, fetched straight from Keycloak (not through the frontend). */
    public String jwkSetUriOf(AccountKind kind) {
        String base = Objects.isNull(keycloakInternalUrl) || keycloakInternalUrl.isBlank() ? keycloakUrl : keycloakInternalUrl;
        return trim(base) + "/realms/" + kind.realm() + "/protocol/openid-connect/certs";
    }

    private static String trim(String url) {
        return url.replaceAll("/+$", "");
    }
}
