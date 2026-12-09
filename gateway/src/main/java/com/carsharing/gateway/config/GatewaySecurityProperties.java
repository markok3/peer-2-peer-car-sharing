package com.carsharing.gateway.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Which access tokens the gateway accepts: the same three-issuer allow-list as the services
 * ({@code shared.infrastructure.security.SecurityProperties}).
 *
 * @param keycloakUrl         Keycloak's public URL, as it appears in the tokens' {@code iss}
 * @param keycloakInternalUrl where the gateway fetches the realms' signing keys (inside Compose: {@code keycloak:8080})
 * @param realms              the trusted realms: renters, hosts, staff
 * @param audience            the audience every token must carry
 */
@ConfigurationProperties("app.security")
public record GatewaySecurityProperties(String keycloakUrl, String keycloakInternalUrl, List<String> realms,
                                        String audience) {

    public String issuerOf(String realm) {
        return keycloakUrl + "/realms/" + realm;
    }

    public String jwkSetUriOf(String realm) {
        return keycloakInternalUrl + "/realms/" + realm + "/protocol/openid-connect/certs";
    }
}
