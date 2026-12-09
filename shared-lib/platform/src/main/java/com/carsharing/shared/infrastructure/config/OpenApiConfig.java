package com.carsharing.shared.infrastructure.config;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI: an "Authorize" button that takes a Keycloak access token. The current-account parameters are
 * filled from that token, so they are hidden from the documented request.
 */
@Configuration
@OpenAPIDefinition(security = @SecurityRequirement(name = "bearer-jwt"))
@SecurityScheme(name = "bearer-jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

    static {
        SpringDocUtils.getConfig()
                .addAnnotationsToIgnore(CurrentAccount.class)
                .addRequestWrapperToIgnore(AuthenticatedUser.class);
    }
}
