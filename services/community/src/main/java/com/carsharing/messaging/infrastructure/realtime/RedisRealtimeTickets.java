package com.carsharing.messaging.infrastructure.realtime;

import com.carsharing.messaging.application.port.IRealtimeTickets;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * WebSocket tickets kept in memory: 256 random bits, used once, valid for a few seconds. One API instance only (the
 * WebSocket broker is in memory too); with several instances, keep them in Redis behind the same port.
 */
@Component
@RequiredArgsConstructor
public class InMemoryRealtimeTickets implements IRealtimeTickets {

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final Clock clock;

    @Override
    public Ticket issue(ParticipantRole role, UUID accountId, Duration ttl) {
        Instant now = clock.instant();
        pending.values().removeIf(ticket -> ticket.expiredAt(now));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = now.plus(ttl);
        pending.put(value, new Pending(role, accountId, expiresAt));
        return new Ticket(value, expiresAt);
    }

    /** The session's owner, if the ticket exists and has not expired. A ticket works once. */
    Optional<RealtimePrincipal> redeem(String ticket) {
        if (Objects.isNull(ticket) || ticket.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(pending.remove(ticket))
                .filter(found -> !found.expiredAt(clock.instant()))
                .map(found -> new RealtimePrincipal(found.role(), found.accountId()));
    }

    private record Pending(ParticipantRole role, UUID accountId, Instant expiresAt) {

        boolean expiredAt(Instant now) {
            return !now.isBefore(expiresAt);
        }
    }
}
