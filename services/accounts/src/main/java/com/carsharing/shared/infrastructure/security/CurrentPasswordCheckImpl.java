package com.carsharing.shared.infrastructure.security;

import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.TooManyAttemptsException;
import com.carsharing.shared.security.ICurrentPasswordCheck;
import com.carsharing.shared.security.ILoginAccounts;
import com.carsharing.shared.security.enums.AccountKind;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.stereotype.Component;

/**
 * Checks the current password with the identity provider and counts wrong ones per account in Redis, so every
 * replica of the accounts service sees the same count and a restart forgets nothing: a sliding window, one sorted set
 * per account ({@code accounts:wrong-passwords:<kind>:<id>}, the time of each wrong password as score, expiring with
 * the window). If Redis can't be reached the check goes on without counting (logged): the identity provider's own
 * brute-force protection and the gateway's rate limit on these endpoints still hold.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CurrentPasswordCheckImpl implements ICurrentPasswordCheck {

    private static final Duration WINDOW = Duration.ofMinutes(WINDOW_MINUTES);
    private static final String KEY_PREFIX = "accounts:wrong-passwords:";

    private final ILoginAccounts loginAccounts;
    private final StringRedisTemplate redis;
    private final Clock clock;

    @Override
    public void confirm(AccountKind kind, UUID accountId, Email email, String password) {
        String key = KEY_PREFIX + kind.name() + ":" + accountId;
        ensureNotLocked(key);
        if (Objects.isNull(password) || password.isEmpty()
                || !loginAccounts.verifyPassword(kind, email, password)) {
            recordWrongAttempt(key);
            throw new FieldRuleViolationException("currentPassword", "Your current password is not correct");
        }
        forget(key);
    }

    private void ensureNotLocked(String key) {
        long now = clock.millis();
        Long count;
        Set<TypedTuple<String>> oldest;
        try {
            redis.opsForZSet().removeRangeByScore(key, Double.NEGATIVE_INFINITY, now - WINDOW.toMillis());
            count = redis.opsForZSet().zCard(key);
            if (Objects.isNull(count) || count < MAX_WRONG_ATTEMPTS) {
                return;
            }
            oldest = redis.opsForZSet().rangeWithScores(key, 0, 0);
        } catch (DataAccessException unreachable) {
            log.warn("Wrong-password count unavailable, checking without it: {}", unreachable.getMessage());
            return;
        }
        long oldestAt = Objects.requireNonNullElse(oldest, Set.<TypedTuple<String>>of()).stream()
                .map(TypedTuple::getScore)
                .filter(Objects::nonNull)
                .mapToLong(Double::longValue)
                .findFirst()
                .orElse(now);
        Duration retryAfter = Duration.ofMillis(Math.max(0, oldestAt + WINDOW.toMillis() - now));
        long minutes = Math.max(1, (retryAfter.toSeconds() + 59) / 60);
        throw new TooManyAttemptsException("Too many wrong passwords. Try again in %d minute%s."
                .formatted(minutes, minutes == 1 ? "" : "s"), retryAfter);
    }

    private void recordWrongAttempt(String key) {
        long now = clock.millis();
        try {
            redis.opsForZSet().add(key, now + ":" + UUID.randomUUID(), now);
            redis.expire(key, WINDOW);
        } catch (DataAccessException unreachable) {
            log.warn("Wrong password not counted: {}", unreachable.getMessage());
        }
    }

    private void forget(String key) {
        try {
            redis.delete(key);
        } catch (DataAccessException unreachable) {
            log.warn("Wrong-password count not cleared: {}", unreachable.getMessage());
        }
    }
}
