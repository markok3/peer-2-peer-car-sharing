package com.carsharing.support.infrastructure.listing;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

/**
 * The {@code listing} HTTP service group (migration step 7, platform README "HTTP clients between services"): base
 * URL and timeouts from {@code spring.http.serviceclient.listing.*}, and on every call a client-credentials token of
 * the support service's own client in the {@code services} realm (D13), from {@code
 * spring.security.oauth2.client.registration.services}. The token is fetched once and reused until it expires; it is
 * the service's identity, never the calling user's, so it works in listeners and jobs too.
 */
@Configuration
@ImportHttpServices(group = ListingClientConfig.GROUP, types = ListedCarsClient.class)
public class ListingClientConfig {

    static final String GROUP = "listing";

    private static final String REGISTRATION = "services";

    /** The principal the service token is kept under: the service itself. */
    private static final Authentication SERVICE = new AnonymousAuthenticationToken("support-service",
            "support-service", AuthorityUtils.createAuthorityList("ROLE_SERVICE"));

    @Bean
    RestClientHttpServiceGroupConfigurer supportListingClientToken(ClientRegistrationRepository registrations,
                                                                   OAuth2AuthorizedClientService authorizedClients) {
        AuthorizedClientServiceOAuth2AuthorizedClientManager manager =
                new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients);
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder().clientCredentials().build());
        OAuth2ClientHttpRequestInterceptor token = new OAuth2ClientHttpRequestInterceptor(manager);
        token.setClientRegistrationIdResolver(request -> REGISTRATION);
        token.setPrincipalResolver(request -> SERVICE);
        return groups -> groups.filterByName(GROUP)
                .forEachClient((group, builder) -> builder.requestInterceptor(token));
    }
}
