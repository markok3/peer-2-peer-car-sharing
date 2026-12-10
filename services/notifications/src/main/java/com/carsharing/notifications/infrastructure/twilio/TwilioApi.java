package com.carsharing.notifications.infrastructure.twilio;

import com.carsharing.notifications.NotificationDeliveryException;
import com.carsharing.notifications.RecipientNotAllowedException;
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

    /** Twilio's "The phone number is unverified": a trial account texts only numbers verified in its console. */
    private static final int UNVERIFIED_TRIAL_NUMBER = 21608;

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

    static RestClient client(RestClient.Builder builder, String baseUrl, NotificationProperties.Twilio twilio) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(twilio.timeoutSeconds()));
        requestFactory.setReadTimeout(Duration.ofSeconds(twilio.timeoutSeconds()));
        return builder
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
     * A failed call as Notifications' own exception. Permanent: 400, Twilio refuses this message or number (invalid
     * or landline number, country not allowed in Geo permissions, the number sent STOP) and will again; and error
     * 21608 (HTTP 403), a trial account may not text this unverified number ({@link RecipientNotAllowedException}).
     * Everything else may work later and is retried: other 401/403 (wrong credentials, fixed in {@code .env.local}
     * and restarted), 429, 5xx and network errors.
     */
    static NotificationDeliveryException failure(String what, RestClientException ex) {
        if (ex instanceof RestClientResponseException response) {
            Optional<TwilioError> error = error(response);
            String detail = error
                    .map(e -> "error %s: %s".formatted(e.code(), e.message()))
                    .orElse(response.getResponseBodyAsString());
            String message = "Twilio refused to %s (HTTP %s, %s)".formatted(what, response.getStatusCode().value(),
                    detail);
            if (error.map(TwilioError::code).filter(code -> code == UNVERIFIED_TRIAL_NUMBER).isPresent()) {
                return new RecipientNotAllowedException(message, ex);
            }
            boolean permanent = response.getStatusCode().value() == HttpStatus.BAD_REQUEST.value();
            return new NotificationDeliveryException(message, permanent, ex);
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
