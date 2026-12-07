package com.carsharing.notifications.infrastructure.twilio;

import com.carsharing.notifications.NotificationDeliveryException;
import com.carsharing.notifications.application.config.NotificationProperties;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * What the Twilio adapters share: an HTTP client for one Twilio API (basic auth with the account SID and auth token,
 * timeouts) and the translation of Twilio's errors. Only {@code notifications.infrastructure.twilio} knows Twilio.
 */
final class TwilioApi {

    private TwilioApi() {
    }

    /** Fails at startup when the account is not configured, naming the missing environment variables. */
    static void requireAccount(NotificationProperties.Twilio twilio, String usedBy) {
        if (!StringUtils.hasText(twilio.accountSid()) || !StringUtils.hasText(twilio.authToken())) {
            throw new IllegalStateException(usedBy + " needs TWILIO_ACCOUNT_SID and TWILIO_AUTH_TOKEN to be set "
                    + "(locally in .env.local)");
        }
        if (!twilio.accountSid().startsWith("AC")) {
            throw new IllegalStateException("TWILIO_ACCOUNT_SID must be the account SID (AC...), not an API key");
        }
    }

    static RestClient client(String baseUrl, NotificationProperties.Twilio twilio) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(twilio.timeoutSeconds()));
        requestFactory.setReadTimeout(Duration.ofSeconds(twilio.timeoutSeconds()));
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeaders(headers -> headers.setBasicAuth(twilio.accountSid(), twilio.authToken()))
                .build();
    }

    /** Twilio's error code of an error answer, when its body has one. */
    static Optional<Integer> errorCode(RestClientResponseException ex) {
        return error(ex).map(TwilioError::code);
    }

    /**
     * A failed call as Notifications' own exception. Only 400 is permanent: Twilio refuses this message or number
     * (invalid or landline number, country not allowed in Geo permissions, the number sent STOP) and will again.
     * Everything else may work later and is retried: 401/403 (wrong credentials, fixed in {@code .env.local} and
     * restarted), 429, 5xx and network errors.
     */
    static NotificationDeliveryException failure(String what, RestClientException ex) {
        if (ex instanceof RestClientResponseException response) {
            boolean permanent = response.getStatusCode().value() == HttpStatus.BAD_REQUEST.value();
            String detail = error(response)
                    .map(error -> "error %s: %s".formatted(error.code(), error.message()))
                    .orElse(response.getResponseBodyAsString());
            return new NotificationDeliveryException("Twilio refused to %s (HTTP %s, %s)".formatted(what,
                    response.getStatusCode().value(), detail), permanent, ex);
        }
        return NotificationDeliveryException.transientFailure("Twilio could not be reached to %s: %s"
                .formatted(what, ex.getMessage()), ex);
    }

    private static Optional<TwilioError> error(RestClientResponseException ex) {
        try {
            return Optional.ofNullable(ex.getResponseBodyAs(TwilioError.class))
                    .filter(error -> Objects.nonNull(error.code()));
        } catch (RuntimeException unreadable) {
            return Optional.empty();
        }
    }
}
