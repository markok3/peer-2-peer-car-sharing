package com.carsharing.messaging.infrastructure.realtime;

import com.carsharing.messaging.application.port.IRealtimeTickets;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.shared.domain.ServiceUnavailableException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * WebSocket tickets in Redis: 256 random bits, used once ({@code GETDEL}), expiring after a few seconds
 * ({@code messaging:realtime-ticket:<ticket>} → {@code <role>:<account id>}). A ticket issued by one replica can open
 * the WebSocket on another. Without Redis no ticket is issued (503) and none is redeemed: the web app keeps trying
 * to reconnect, and chat itself (REST) goes on.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisRealtimeTickets implements IRealtimeTickets {

    private static final String KEY_PREFIX = "messaging:realtime-ticket:";

    private final SecureRandom random = new SecureRandom();
    private final StringRedisTemplate redis;
    private final Clock clock;

    @Override
    public Ticket issue(ParticipantRole role, UUID accountId, Duration ttl) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = clock.instant().plus(ttl);
        try {
            redis.opsForValue().set(KEY_PREFIX + value, role.name() + ":" + accountId, ttl);
        } catch (DataAccessException unreachable) {
            throw new ServiceUnavailableException("Live updates are unavailable right now", unreachable);
        }
        return new Ticket(value, expiresAt);
    }

    /** The session's owner, if the ticket exists and has not expired. A ticket works once. */
    Optional<RealtimePrincipal> redeem(String ticket) {
        if (Objects.isNull(ticket) || ticket.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(redis.opsForValue().getAndDelete(KEY_PREFIX + ticket))
                    .map(RedisRealtimeTickets::principalOf);
        } catch (DataAccessException unreachable) {
            log.warn("Realtime ticket not redeemed, Redis unavailable: {}", unreachable.getMessage());
            return Optional.empty();
        }
    }

    private static RealtimePrincipal principalOf(String owner) {
        int separator = owner.indexOf(':');
        return new RealtimePrincipal(ParticipantRole.valueOf(owner.substring(0, separator)),
                UUID.fromString(owner.substring(separator + 1)));
    }
}
