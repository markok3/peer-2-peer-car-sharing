package com.carsharing.shared.infrastructure.security.keycloak;

import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.shared.security.ILoginAccounts;
import com.carsharing.shared.security.LoginAccountsUnavailableException;
import com.carsharing.shared.security.enums.AccountKind;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * {@link ILoginAccounts} on Keycloak's Admin REST API, with a client-credentials token of the realm's admin client
 * ({@link KeycloakAdminProperties}), cached until shortly before it expires. Only this class knows Keycloak's URLs,
 * representations and errors; it translates them into the shared kernel's exceptions.
 * <p>
 * A user is read whole and written back whole ({@code GET} then {@code PUT users/{id}}), so a change never drops
 * attributes Keycloak keeps. The realms use the email as the username ({@code registrationEmailAsUsername}), so
 * changing the email changes the username too.
 */
@Slf4j
@Component
public class KeycloakLoginAccounts implements ILoginAccounts {

    private static final ParameterizedTypeReference<Map<String, Object>> OBJECT = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST =
            new ParameterizedTypeReference<>() {
            };
    /** A cached token is renewed this long before it expires. */
    private static final long EXPIRY_MARGIN_SECONDS = 30;

    private final KeycloakAdminProperties properties;
    private final Clock clock;
    private final RestClient keycloak;
    private final Map<AccountKind, ServiceToken> tokens = new ConcurrentHashMap<>();

    public KeycloakLoginAccounts(KeycloakAdminProperties properties, Clock clock, RestClient.Builder restClients) {
        this.properties = properties;
        this.clock = clock;
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(properties.timeout());
        timeouts.setReadTimeout(properties.timeout());
        this.keycloak = restClients
                .baseUrl(properties.baseUrl().replaceAll("/+$", ""))
                .requestFactory(timeouts)
                .build();
    }

    @Override
    public void changeName(AccountKind kind, UUID accountId, PersonName name) {
        call("change the name", () -> {
            Map<String, Object> user = readUser(kind, accountId);
            user.put("firstName", name.firstName());
            user.put("lastName", name.lastName());
            writeUser(kind, accountId, user);
            return null;
        });
    }

    @Override
    public boolean isEmailTaken(AccountKind kind, Email email) {
        return call("look up the email", () -> {
            List<Map<String, Object>> users = keycloak.get()
                    .uri("/admin/realms/{realm}/users?email={email}&exact=true&briefRepresentation=true",
                            kind.realm(), email.value())
                    .headers(headers -> headers.setBearerAuth(serviceToken(kind)))
                    .retrieve()
                    .body(LIST);
            return Objects.requireNonNullElse(users, List.<Map<String, Object>>of()).stream()
                    .map(user -> user.get("email"))
                    .anyMatch(found -> email.value().equalsIgnoreCase(String.valueOf(found)));
        });
    }

    @Override
    public void changeEmail(AccountKind kind, UUID accountId, Email email) {
        try {
            call("change the email", () -> {
                Map<String, Object> user = readUser(kind, accountId);
                user.put("email", email.value());
                user.put("username", email.value());
                user.put("emailVerified", true);
                writeUser(kind, accountId, user);
                return null;
            });
        } catch (LoginAccountsUnavailableException ex) {
            if (ex.getCause() instanceof RestClientResponseException response
                    && response.getStatusCode().isSameCodeAs(HttpStatus.CONFLICT)) {
                throw new FieldRuleViolationException("newEmail", "Another account already uses this email");
            }
            throw ex;
        }
    }

    @Override
    public boolean verifyPassword(AccountKind kind, Email email, String password) {
        String secret = secretOf(kind);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", properties.clientId());
        form.add("client_secret", secret);
        form.add("username", email.value());
        form.add("password", password);
        form.add("scope", "openid");
        Map<String, Object> tokenResponse;
        try {
            tokenResponse = keycloak.post()
                    .uri("/realms/{realm}/protocol/openid-connect/token", kind.realm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(OBJECT);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().isSameCodeAs(HttpStatus.UNAUTHORIZED)
                    || ex.getStatusCode().isSameCodeAs(HttpStatus.BAD_REQUEST)) {
                return false; // invalid_grant: wrong password (or a login that cannot sign in at all)
            }
            throw new LoginAccountsUnavailableException("Keycloak could not check the password", ex);
        } catch (RestClientException ex) {
            throw new LoginAccountsUnavailableException("Keycloak could not check the password", ex);
        }
        endCheckSession(kind, secret, tokenResponse);
        return true;
    }

    @Override
    public void changePassword(AccountKind kind, UUID accountId, String newPassword) {
        String token = call("sign in as the admin client", () -> serviceToken(kind));
        try {
            keycloak.put()
                    .uri("/admin/realms/{realm}/users/{id}/reset-password", kind.realm(), accountId)
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("type", "password", "value", newPassword, "temporary", false))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().isSameCodeAs(HttpStatus.BAD_REQUEST)) {
                throw new FieldRuleViolationException("newPassword", policyMessage(ex));
            }
            throw new LoginAccountsUnavailableException("Keycloak could not change the password", ex);
        } catch (RestClientException ex) {
            throw new LoginAccountsUnavailableException("Keycloak could not change the password", ex);
        }
    }

    @Override
    public void signOutOtherSessions(AccountKind kind, UUID accountId, String currentSessionId) {
        call("sign out the other sessions", () -> {
            List<Map<String, Object>> sessions = keycloak.get()
                    .uri("/admin/realms/{realm}/users/{id}/sessions", kind.realm(), accountId)
                    .headers(headers -> headers.setBearerAuth(serviceToken(kind)))
                    .retrieve()
                    .body(LIST);
            Objects.requireNonNullElse(sessions, List.<Map<String, Object>>of()).stream()
                    .map(session -> String.valueOf(session.get("id")))
                    .filter(sessionId -> !sessionId.equals(currentSessionId))
                    .forEach(sessionId -> keycloak.delete()
                            .uri("/admin/realms/{realm}/sessions/{session}", kind.realm(), sessionId)
                            .headers(headers -> headers.setBearerAuth(serviceToken(kind)))
                            .retrieve()
                            .toBodilessEntity());
            return null;
        });
    }

    private Map<String, Object> readUser(AccountKind kind, UUID accountId) {
        Map<String, Object> user = keycloak.get()
                .uri("/admin/realms/{realm}/users/{id}", kind.realm(), accountId)
                .headers(headers -> headers.setBearerAuth(serviceToken(kind)))
                .retrieve()
                .body(OBJECT);
        return new HashMap<>(Objects.requireNonNull(user, "Keycloak returned no user"));
    }

    private void writeUser(AccountKind kind, UUID accountId, Map<String, Object> user) {
        keycloak.put()
                .uri("/admin/realms/{realm}/users/{id}", kind.realm(), accountId)
                .headers(headers -> headers.setBearerAuth(serviceToken(kind)))
                .contentType(MediaType.APPLICATION_JSON)
                .body(user)
                .retrieve()
                .toBodilessEntity();
    }

    /** The password check opened a session; it is only proof, so it is ended right away. */
    private void endCheckSession(AccountKind kind, String secret, Map<String, Object> tokenResponse) {
        Object refreshToken = Objects.isNull(tokenResponse) ? null : tokenResponse.get("refresh_token");
        if (Objects.isNull(refreshToken)) {
            return;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.clientId());
        form.add("client_secret", secret);
        form.add("refresh_token", refreshToken.toString());
        try {
            keycloak.post()
                    .uri("/realms/{realm}/protocol/openid-connect/logout", kind.realm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            log.warn("Could not end the password check's session in realm {}: {}", kind.realm(), ex.getMessage());
        }
    }

    /** A client-credentials token of the realm's admin client, cached until shortly before it expires. */
    private String serviceToken(AccountKind kind) {
        Instant now = clock.instant();
        ServiceToken cached = tokens.get(kind);
        if (Objects.nonNull(cached) && cached.validAt(now)) {
            return cached.value();
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", secretOf(kind));
        Map<String, Object> response = keycloak.post()
                .uri("/realms/{realm}/protocol/openid-connect/token", kind.realm())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(OBJECT);
        if (Objects.isNull(response) || Objects.isNull(response.get("access_token"))) {
            throw new IllegalStateException("Keycloak returned no service account token for realm " + kind.realm());
        }
        long expiresIn = response.get("expires_in") instanceof Number seconds ? seconds.longValue() : 60;
        ServiceToken token = new ServiceToken(response.get("access_token").toString(),
                now.plusSeconds(Math.max(0, expiresIn - EXPIRY_MARGIN_SECONDS)));
        tokens.put(kind, token);
        return token.value();
    }

    private String secretOf(AccountKind kind) {
        return properties.secretOf(kind).orElseThrow(() -> new IllegalStateException(
                "Logins of realm %s cannot be changed: app.security.keycloak.client-secrets.%s is not set"
                        .formatted(kind.realm(), kind.realm())));
    }

    /** Runs an Admin API call and turns Keycloak's failures into {@link LoginAccountsUnavailableException}. */
    private <T> T call(String what, Supplier<T> action) {
        try {
            return action.get();
        } catch (RestClientResponseException ex) {
            log.warn("Keycloak refused to {}: {} {}", what, ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new LoginAccountsUnavailableException("Keycloak could not " + what, ex);
        } catch (ResourceAccessException ex) {
            throw new LoginAccountsUnavailableException("Keycloak could not be reached to " + what, ex);
        }
    }

    /** Keycloak's reason for refusing a password, e.g. "Invalid password: minimum length 10." */
    private static String policyMessage(RestClientResponseException ex) {
        return Optional.ofNullable(ex.getResponseBodyAs(OBJECT))
                .map(body -> body.get("error_description"))
                .map(Object::toString)
                .filter(text -> !text.isBlank())
                .map(KeycloakLoginAccounts::readable)
                .orElse("This password is not allowed. Choose another one.");
    }

    /** "Invalid password: minimum length 10." → "The password must be at least 10 characters long." and so on. */
    private static String readable(String keycloakMessage) {
        String text = keycloakMessage.strip();
        if (text.startsWith("Invalid password: minimum length")) {
            return "The password must be at least %s characters long.".formatted(text.replaceAll("\\D", ""));
        }
        if (text.startsWith("Invalid password: maximum length")) {
            return "The password must be at most %s characters long.".formatted(text.replaceAll("\\D", ""));
        }
        if (text.contains("must not be equal to the username") || text.contains("must not be equal to the email")) {
            return "The password must not be your email.";
        }
        return text;
    }

    private record ServiceToken(String value, Instant expiresAt) {

        boolean validAt(Instant now) {
            return now.isBefore(expiresAt);
        }
    }
}
