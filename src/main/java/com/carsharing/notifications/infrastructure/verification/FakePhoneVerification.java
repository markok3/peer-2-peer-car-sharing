package com.carsharing.notifications.infrastructure.verification;

import com.carsharing.notifications.IPhoneVerification;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.shared.domain.PhoneNumber;
import jakarta.annotation.PostConstruct;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Local development ({@code app.notifications.phone-verification.provider=fake}, the default): writes the code to
 * the log instead of sending an SMS. Codes live in memory for ten minutes, so they are lost on restart and not
 * shared between instances; {@link TwilioVerifyPhoneVerification} replaces this class in production.
 * <p>
 * {@code app.notifications.phone-verification.fixed-code} ({@code PHONE_VERIFICATION_FIXED_CODE}, local development
 * and scripts/seed-demo.sh only) makes every code that value instead of a random one, so nobody has to read the log.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.notifications.phone-verification.provider", havingValue = "fake",
        matchIfMissing = true)
@RequiredArgsConstructor
public class FakePhoneVerification implements IPhoneVerification {

    private static final Duration CODE_VALIDITY = Duration.ofMinutes(10);

    private final SecureRandom random = new SecureRandom();
    private final Map<String, PendingCode> pendingCodes = new ConcurrentHashMap<>();
    private final Clock clock;
    private final NotificationProperties properties;

    @PostConstruct
    void warn() {
        log.warn("Phone verification uses the fake provider: no codes are sent by SMS{}", fixedCode().isEmpty()
                ? " (codes are in the log)" : ", every code is " + fixedCode());
    }

    @Override
    public void sendCode(PhoneNumber phoneNumber) {
        String code = fixedCode().isEmpty() ? "%06d".formatted(random.nextInt(1_000_000)) : fixedCode();
        pendingCodes.put(phoneNumber.value(), new PendingCode(code, clock.instant().plus(CODE_VALIDITY)));
        log.info("Phone verification code for {} (not sent, provider=fake): {}", phoneNumber.value(), code);
    }

    @Override
    public boolean checkCode(PhoneNumber phoneNumber, String code) {
        PendingCode pending = pendingCodes.get(phoneNumber.value());
        boolean valid = Objects.nonNull(pending) && pending.code().equals(code)
                && clock.instant().isBefore(pending.expiresAt());
        if (valid) {
            pendingCodes.remove(phoneNumber.value());
        }
        return valid;
    }

    private String fixedCode() {
        String fixed = properties.phoneVerification().fixedCode();
        return StringUtils.hasText(fixed) ? fixed.strip() : "";
    }

    private record PendingCode(String code, Instant expiresAt) {
    }
}
