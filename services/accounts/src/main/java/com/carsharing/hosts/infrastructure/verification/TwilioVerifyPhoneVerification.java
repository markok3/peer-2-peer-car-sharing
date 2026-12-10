package com.carsharing.hosts.infrastructure.verification;

import com.carsharing.hosts.application.config.PhoneVerificationProperties;
import com.carsharing.hosts.application.port.IPhoneVerification;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.PhoneNumber;
import com.carsharing.shared.domain.ServiceUnavailableException;
import com.carsharing.shared.domain.TooManyAttemptsException;
import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Verifies hosts' mobile numbers with Twilio Verify, which generates, sends, stores and expires the code
 * ({@code app.hosts.phone-verification.provider=twilio}). Hosts' own adapter (context map decisions v1, D4): it moved
 * here from Notifications, so verifying a number no longer goes through another module. It shares only the Twilio
 * account (the same environment variables) with Notifications' SMS provider.
 * <p>
 * Answers the host's form can show: a number Twilio refuses (HTTP 400) is a {@code phoneNumber} field error, a trial
 * account that may not text an unverified number (error 21608) is a field error that says so, too many attempts are a
 * 429, and everything else (wrong credentials, 429 from the API, 5xx, network) is a 503 to try again.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.hosts.phone-verification.provider", havingValue = "twilio")
@RequiredArgsConstructor
public class TwilioVerifyPhoneVerification implements IPhoneVerification {

    /** Max send attempts (60203) and max check attempts (60202) reached; Twilio lets the code expire meanwhile. */
    private static final Set<Integer> TOO_MANY_ATTEMPTS = Set.of(60202, 60203);
    private static final Duration WAIT_AFTER_TOO_MANY_ATTEMPTS = Duration.ofMinutes(10);
    /** Twilio's "The phone number is unverified": a trial account texts only numbers verified in its console. */
    private static final int UNVERIFIED_TRIAL_NUMBER = 21608;
    private static final String NOT_ALLOWED_MESSAGE = "We can't text this number yet: our SMS account is a trial "
            + "and only texts numbers verified in its Twilio console. Verify the number there, or use one that is.";

    private final PhoneVerificationProperties properties;
    /** Spring Boot's builder, so every call is traced (observation) and carries the trace to the other side. */
    private final RestClient.Builder restClients;
    private RestClient verify;

    @PostConstruct
    void connect() {
        PhoneVerificationProperties.Twilio account = properties.twilio();
        if (!StringUtils.hasText(account.accountSid()) || !StringUtils.hasText(account.authToken())) {
            throw new IllegalStateException("app.hosts.phone-verification.provider=twilio needs TWILIO_ACCOUNT_SID "
                    + "and TWILIO_AUTH_TOKEN to be set (locally in .env.local)");
        }
        if (!account.accountSid().startsWith("AC")) {
            throw new IllegalStateException("TWILIO_ACCOUNT_SID must be the account SID (AC...), not an API key");
        }
        if (!StringUtils.hasText(account.verifyServiceSid()) || !account.verifyServiceSid().startsWith("VA")) {
            throw new IllegalStateException("app.hosts.phone-verification.provider=twilio needs "
                    + "TWILIO_VERIFY_SERVICE_SID (VA..., Twilio Console → Verify → Services)");
        }
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(account.timeoutSeconds()));
        requestFactory.setReadTimeout(Duration.ofSeconds(account.timeoutSeconds()));
        this.verify = restClients
                .baseUrl(account.verifyUrl() + "/v2/Services/" + account.verifyServiceSid().strip())
                .requestFactory(requestFactory)
                .defaultHeaders(headers -> headers.setBasicAuth(account.accountSid(), account.authToken()))
                .build();
        log.info("Phone numbers are verified with Twilio Verify");
    }

    @Override
    public void sendCode(PhoneNumber phoneNumber) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", phoneNumber.value());
        form.add("Channel", "sms");
        if (StringUtils.hasText(properties.locale())) {
            form.add("Locale", properties.locale().strip());
        }
        try {
            verify.post()
                    .uri("/Verifications")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            if (tooManyAttempts(ex)) {
                throw new TooManyAttemptsException("Too many codes were sent to this number. Try again in 10 "
                        + "minutes.", WAIT_AFTER_TOO_MANY_ATTEMPTS);
            }
            throw failure("send a verification code", ex,
                    "We couldn't text a code to this number. Check it, or use another mobile number.");
        } catch (RestClientException ex) {
            throw unreachable("send a verification code", ex);
        }
    }

    @Override
    public boolean checkCode(PhoneNumber phoneNumber, String code) {
        if (!StringUtils.hasText(code)) {
            return false;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", phoneNumber.value());
        form.add("Code", code.strip());
        try {
            Map<?, ?> check = verify.post()
                    .uri("/VerificationCheck")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            return Optional.ofNullable(check).map(body -> body.get("status"))
                    .map(status -> Objects.equals("approved", status))
                    .orElse(false);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return false;
            }
            if (tooManyAttempts(ex)) {
                throw new TooManyAttemptsException("Too many wrong codes. Ask for a new code in 10 minutes.",
                        WAIT_AFTER_TOO_MANY_ATTEMPTS);
            }
            throw failure("check a verification code", ex,
                    "We couldn't check the code for this number. Ask for a new code.");
        } catch (RestClientException ex) {
            throw unreachable("check a verification code", ex);
        }
    }

    private static boolean tooManyAttempts(RestClientResponseException ex) {
        return ex.getStatusCode().value() == HttpStatus.TOO_MANY_REQUESTS.value()
                || errorOf(ex).map(TwilioError::code).filter(TOO_MANY_ATTEMPTS::contains).isPresent();
    }

    /** An answer from Twilio: a refused number is the host's to fix, anything else may work later. */
    private static RuntimeException failure(String what, RestClientResponseException ex, String refusedMessage) {
        Optional<TwilioError> error = errorOf(ex);
        String detail = error.map(e -> "error %s: %s".formatted(e.code(), e.message()))
                .orElse(ex.getResponseBodyAsString());
        String message = "Twilio refused to %s (HTTP %s, %s)".formatted(what, ex.getStatusCode().value(), detail);
        if (error.map(TwilioError::code).filter(code -> code == UNVERIFIED_TRIAL_NUMBER).isPresent()) {
            log.warn("Phone verification refused: {}", message);
            return new FieldRuleViolationException("phoneNumber", NOT_ALLOWED_MESSAGE);
        }
        if (ex.getStatusCode().value() == HttpStatus.BAD_REQUEST.value()) {
            log.warn("Phone verification refused: {}", message);
            return new FieldRuleViolationException("phoneNumber", refusedMessage);
        }
        return new ServiceUnavailableException("We couldn't send the text right now. Please try again in a moment.",
                new IllegalStateException(message, ex));
    }

    private static RuntimeException unreachable(String what, RestClientException ex) {
        return new ServiceUnavailableException("We couldn't send the text right now. Please try again in a moment.",
                new IllegalStateException("Twilio could not be reached to %s: %s".formatted(what, ex.getMessage()),
                        ex));
    }

    private static Optional<TwilioError> errorOf(RestClientResponseException ex) {
        try {
            return Optional.ofNullable(ex.getResponseBodyAs(TwilioError.class))
                    .filter(error -> Objects.nonNull(error.code()));
        } catch (RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    /** Twilio's error body. */
    private record TwilioError(Integer code, String message, Integer status) {
    }
}
