package com.carsharing.notifications.infrastructure.verification;

import com.carsharing.shared.domain.PhoneNumber;
import com.carsharing.notifications.IPhoneVerification;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development ({@code app.notifications.phone-verification.provider=log}, the default): writes the code to the log instead
 * of sending an SMS. Codes live in memory for ten minutes, so they are lost on restart and not shared between
 * instances; a real provider (for example Twilio Verify) replaces this class in production.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.notifications.phone-verification.provider", havingValue = "log", matchIfMissing = true)
public class LoggingPhoneVerification implements IPhoneVerification {

    private static final Duration CODE_VALIDITY = Duration.ofMinutes(10);

    private final SecureRandom random = new SecureRandom();
    private final Map<String, PendingCode> pendingCodes = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoggingPhoneVerification(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void sendCode(PhoneNumber phoneNumber) {
        String code = "%06d".formatted(random.nextInt(1_000_000));
        pendingCodes.put(phoneNumber.value(), new PendingCode(code, clock.instant().plus(CODE_VALIDITY)));
        log.info("Phone verification code for {} (not sent, provider=log): {}", phoneNumber.value(), code);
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

    private record PendingCode(String code, Instant expiresAt) {
    }
}
