package com.carsharing.hosts.infrastructure.verification;

import com.carsharing.hosts.application.config.PhoneVerificationProperties;
import com.carsharing.hosts.application.port.IPhoneVerification;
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
 * Local development: no SMS is sent. The code is written to the log (or is the fixed code, which
 * {@code scripts/seed-demo.sh} uses) and kept in memory for 10 minutes.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.hosts.phone-verification.provider", havingValue = "fake", matchIfMissing = true)
@RequiredArgsConstructor
public class FakePhoneVerification implements IPhoneVerification {

    private static final Duration CODE_VALIDITY = Duration.ofMinutes(10);

    private final SecureRandom random = new SecureRandom();
    private final Map<String, PendingCode> pendingCodes = new ConcurrentHashMap<>();
    private final Clock clock;
    private final PhoneVerificationProperties properties;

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
        String fixed = properties.fixedCode();
        return StringUtils.hasText(fixed) ? fixed.strip() : "";
    }

    private record PendingCode(String code, Instant expiresAt) {
    }
}
