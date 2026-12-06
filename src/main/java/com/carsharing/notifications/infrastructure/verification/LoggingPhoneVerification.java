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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development ({@code app.notifications.phone-verification.provider=log}, the default): writes the code to the log instead
 * of sending an SMS. Codes live in memory for ten minutes, so they are lost on restart and not shared between
 * instances; a real provider (for example Twilio Verify) replaces this class in production.
 * <p>
 * {@code app.notifications.phone-verification.fixed-code} (local development and scripts/seed-demo.sh only) makes
 * every code that value instead of a random one, so scripts can confirm a phone number without reading the log.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.notifications.phone-verification.provider", havingValue = "log", matchIfMissing = true)
public class LoggingPhoneVerification implements IPhoneVerification {

    private static final Duration CODE_VALIDITY = Duration.ofMinutes(10);

    private final SecureRandom random = new SecureRandom();
    private final Map<String, PendingCode> pendingCodes = new ConcurrentHashMap<>();
    private final Clock clock;
    private final String fixedCode;

    public LoggingPhoneVerification(Clock clock,
                                    @Value("${app.notifications.phone-verification.fixed-code:}") String fixedCode) {
        this.clock = clock;
        this.fixedCode = fixedCode;
    }

    @Override
    public void sendCode(PhoneNumber phoneNumber) {
        String code = fixedCode.isBlank() ? "%06d".formatted(random.nextInt(1_000_000)) : fixedCode;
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
