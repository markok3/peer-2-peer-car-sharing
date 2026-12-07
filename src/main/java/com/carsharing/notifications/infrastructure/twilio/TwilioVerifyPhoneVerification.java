package com.carsharing.notifications.infrastructure.twilio;

import com.carsharing.notifications.IPhoneVerification;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.shared.domain.PhoneNumber;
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
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * {@code app.notifications.phone-verification.provider=twilio}: Twilio Verify creates, texts, stores and expires
 * the code (10 minutes, 5 checks), so nothing is kept here and any instance can check it.
 * <ul>
 *   <li>send: {@code POST https://verify.twilio.com/v2/Services/{ServiceSid}/Verifications} ({@code To},
 *       {@code Channel=sms}, {@code Locale})</li>
 *   <li>check: {@code POST .../VerificationCheck} ({@code To}, {@code Code}); {@code status=approved} means right.
 *       404 means there is no open code (expired, already used or too many tries): a wrong code.</li>
 * </ul>
 * Needs {@code TWILIO_ACCOUNT_SID}, {@code TWILIO_AUTH_TOKEN} and {@code TWILIO_VERIFY_SERVICE_SID}; the country
 * must be allowed under Verify → Settings → Geo permissions. Too many codes or tries answer 429 to the caller.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.notifications.phone-verification.provider", havingValue = "twilio")
@RequiredArgsConstructor
public class TwilioVerifyPhoneVerification implements IPhoneVerification {

    /** Max send attempts (60203) and max check attempts (60202) reached; Twilio lets the code expire meanwhile. */
    private static final Set<Integer> TOO_MANY_ATTEMPTS = Set.of(60202, 60203);
    private static final Duration WAIT_AFTER_TOO_MANY_ATTEMPTS = Duration.ofMinutes(10);

    private final NotificationProperties properties;
    private RestClient verify;

    @PostConstruct
    void connect() {
        NotificationProperties.Twilio account = properties.twilio();
        TwilioApi.requireAccount(account, "app.notifications.phone-verification.provider=twilio");
        if (!StringUtils.hasText(account.verifyServiceSid()) || !account.verifyServiceSid().startsWith("VA")) {
            throw new IllegalStateException("app.notifications.phone-verification.provider=twilio needs "
                    + "TWILIO_VERIFY_SERVICE_SID (VA..., Twilio Console → Verify → Services)");
        }
        this.verify = TwilioApi.client(account.verifyUrl() + "/v2/Services/" + account.verifyServiceSid().strip(),
                account);
        log.info("Phone numbers are verified with Twilio Verify");
    }

    @Override
    public void sendCode(PhoneNumber phoneNumber) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", phoneNumber.value());
        form.add("Channel", "sms");
        if (StringUtils.hasText(properties.phoneVerification().locale())) {
            form.add("Locale", properties.phoneVerification().locale().strip());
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
            throw TwilioApi.failure("send a verification code", ex);
        } catch (RestClientException ex) {
            throw TwilioApi.failure("send a verification code", ex);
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
            throw TwilioApi.failure("check a verification code", ex);
        } catch (RestClientException ex) {
            throw TwilioApi.failure("check a verification code", ex);
        }
    }

    private static boolean tooManyAttempts(RestClientResponseException ex) {
        return ex.getStatusCode().value() == HttpStatus.TOO_MANY_REQUESTS.value()
                || TwilioApi.errorCode(ex).filter(TOO_MANY_ATTEMPTS::contains).isPresent();
    }
}
