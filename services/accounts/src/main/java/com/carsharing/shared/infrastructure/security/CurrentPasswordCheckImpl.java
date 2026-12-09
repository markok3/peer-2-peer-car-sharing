package com.carsharing.shared.infrastructure.security;

import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.TooManyAttemptsException;
import com.carsharing.shared.security.ICurrentPasswordCheck;
import com.carsharing.shared.security.ILoginAccounts;
import com.carsharing.shared.security.enums.AccountKind;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Checks the current password with the identity provider and counts wrong ones per account in memory (a sliding
 * window). Kept in memory on purpose: it resets on restart and is per instance, which is enough for one instance;
 * several instances need a shared store (Redis) or a gateway rate limit instead. The identity provider's own
 * brute-force protection still counts the same failures.
 */
@Component
@RequiredArgsConstructor
public class CurrentPasswordCheckImpl implements ICurrentPasswordCheck {

    private static final Duration WINDOW = Duration.ofMinutes(WINDOW_MINUTES);

    private final ILoginAccounts loginAccounts;
    private final Clock clock;
    private final Map<String, Deque<Instant>> wrongAttempts = new ConcurrentHashMap<>();

    @Override
    public void confirm(AccountKind kind, UUID accountId, Email email, String password) {
        String key = kind.name() + ":" + accountId;
        ensureNotLocked(key);
        if (Objects.isNull(password) || password.isEmpty()
                || !loginAccounts.verifyPassword(kind, email, password)) {
            recordWrongAttempt(key);
            throw new FieldRuleViolationException("currentPassword", "Your current password is not correct");
        }
        wrongAttempts.remove(key);
    }

    private void ensureNotLocked(String key) {
        Instant now = clock.instant();
        Deque<Instant> attempts = wrongAttempts.get(key);
        if (Objects.isNull(attempts)) {
            return;
        }
        synchronized (attempts) {
            prune(attempts, now);
            if (attempts.size() >= MAX_WRONG_ATTEMPTS) {
                Duration retryAfter = Duration.between(now, attempts.peekFirst().plus(WINDOW));
                long minutes = Math.max(1, (retryAfter.toSeconds() + 59) / 60);
                throw new TooManyAttemptsException("Too many wrong passwords. Try again in %d minute%s."
                        .formatted(minutes, minutes == 1 ? "" : "s"), retryAfter);
            }
        }
    }

    private void recordWrongAttempt(String key) {
        Instant now = clock.instant();
        Deque<Instant> attempts = wrongAttempts.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (attempts) {
            prune(attempts, now);
            attempts.addLast(now);
        }
    }

    private static void prune(Deque<Instant> attempts, Instant now) {
        while (!attempts.isEmpty() && !attempts.peekFirst().plus(WINDOW).isAfter(now)) {
            attempts.removeFirst();
        }
    }
}
